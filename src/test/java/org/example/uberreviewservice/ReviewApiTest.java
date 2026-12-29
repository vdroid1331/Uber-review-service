package org.example.uberreviewservice;

import com.example.contracts.BookingStatus;
import com.example.contracts.BookingView;
import com.example.contracts.ServiceType;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.client.HttpClientErrorException;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

/** Every booking in these tests belongs to rider 7 and driver 3. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestDatabase.class)
class ReviewApiTest {

    private static final RequestPostProcessor RIDER = as("7", "ROLE_RIDER");
    private static final RequestPostProcessor OTHER_RIDER = as("8", "ROLE_RIDER");
    private static final RequestPostProcessor DRIVER = as("3", "ROLE_DRIVER");
    private static final RequestPostProcessor MODERATOR = as("900", "review:moderate");

    @Autowired
    private MockMvcTester mvc;
    @MockitoBean
    private BookingClient bookingClient;
    @Autowired
    private JdbcClient db;

    private static RequestPostProcessor as(String subject, String... authorities) {
        return jwt().jwt(token -> token.subject(subject)).authorities(AuthorityUtils.createAuthorityList(authorities));
    }

    @BeforeEach
    void bookings() {
        when(bookingClient.booking(any())).thenAnswer(call -> booking(call.getArgument(0), BookingStatus.COMPLETED, 3L));
    }

    private static BookingView booking(Long id, BookingStatus status, Long driver) {
        return new BookingView(id, status, 7L, driver, null, null, null, 4, null, null, null, null, null, null, null, null,
                ServiceType.RIDE, List.of(), null, 1, null, null, 0, 100, null, null, null);
    }

    private MvcTestResult create(RequestPostProcessor who, long bookingId, String rating) {
        return mvc.post().uri("/api/v1/reviews").with(who).contentType(MediaType.APPLICATION_JSON)
                .content("{\"bookingId\":%d,\"content\":\"Good\",\"rating\":%s}".formatted(bookingId, rating)).exchange();
    }

    private Number id(MvcTestResult created) throws Exception {
        assertThat(created).hasStatus(201);
        return JsonPath.read(created.getResponse().getContentAsString(), "$.id");
    }

    private MvcTestResult update(RequestPostProcessor who, Number id) {
        return mvc.put().uri("/api/v1/reviews/{id}", id).with(who).contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\":\"Bad\",\"rating\":2}").exchange();
    }

    @Test
    void createReadUpdateDelete() throws Exception {
        Number id = id(create(RIDER, 1, "4.5"));
        assertThat(update(RIDER, id)).hasStatusOk();
        assertThat(mvc.get().uri("/api/v1/reviews/{id}", id).with(RIDER)).bodyJson().extractingPath("$.rating").isEqualTo(2.0);
        assertThat(mvc.delete().uri("/api/v1/reviews/{id}", id).with(RIDER)).hasStatus(204);
        assertThat(mvc.get().uri("/api/v1/reviews/{id}", id).with(RIDER)).hasStatus(404);
    }

    @Test
    void oneReviewPerBooking() {
        assertThat(create(RIDER, 2, "5")).hasStatus(201);
        assertThat(create(RIDER, 2, "5")).hasStatus(409);
    }

    @Test
    void checksTheRatingAndTheBooking() {
        assertThat(create(RIDER, 3, "6")).hasStatus(400).bodyJson().extractingPath("$.errors.rating").isNotNull();
        when(bookingClient.booking(4L)).thenThrow(HttpClientErrorException.create(HttpStatus.NOT_FOUND, "", null, null, null));
        assertThat(create(RIDER, 4, "5")).hasStatus(422);
    }

    @Test
    void ridersOnlyReachTheirOwnReviews() throws Exception {
        assertThat(create(OTHER_RIDER, 5, "5")).hasStatus(422);
        Number id = id(create(RIDER, 5, "5"));
        assertThat(mvc.get().uri("/api/v1/reviews/{id}", id).with(OTHER_RIDER)).hasStatus(404);
        assertThat(update(OTHER_RIDER, id)).hasStatus(404);
        assertThat(mvc.delete().uri("/api/v1/reviews/{id}", id).with(OTHER_RIDER)).hasStatus(404);
        assertThat(mvc.get().uri("/api/v1/reviews").with(OTHER_RIDER)).hasStatusOk().bodyText().isEqualTo("[]");
        assertThat(mvc.get().uri("/api/v1/reviews")).hasStatus(401);
        assertThat(mvc.get().uri("/api/v1/reviews").with(as("900", "ride:view"))).hasStatus(403);
    }

    private MvcTestResult send(HttpMethod method, String path, RequestPostProcessor who, String body) {
        return mvc.method(method).uri("/api/v1/reviews" + path).with(who).contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    private MvcTestResult hide(RequestPostProcessor who, Number id, boolean hidden) {
        return send(HttpMethod.PUT, "/" + id + "/moderation", who, "{\"hidden\":" + hidden + ",\"note\":\"Insult\"}");
    }

    @Test
    void theRatedPersonReportsAndAModeratorDecides() throws Exception {
        Number id = id(create(RIDER, 6, "1"));
        assertThat(mvc.get().uri("/api/v1/reviews/received").with(DRIVER)).hasStatusOk().bodyText().contains("\"id\":" + id + ",").doesNotContain("riderId", "bookingId", "createdAt");
        String reason = "{\"reason\":\"This is an insult\"}";
        assertThat(send(HttpMethod.POST, "/" + id + "/report", RIDER, reason)).hasStatus(404); // the author
        assertThat(send(HttpMethod.POST, "/" + id + "/report", as("4", "ROLE_DRIVER"), reason)).hasStatus(404);
        assertThat(send(HttpMethod.POST, "/" + id + "/report", DRIVER, reason)).hasStatus(204);
        String queue = "/api/v1/reviews/search?state=REPORTED";
        assertThat(mvc.get().uri(queue).with(MODERATOR)).hasStatusOk().bodyJson().isLenientlyEqualTo("{\"items\":[{\"id\":" + id + ",\"reportReason\":\"This is an insult\"}],\"more\":false}");
        assertThat(mvc.get().uri(queue).with(DRIVER)).hasStatus(403);
        assertThat(mvc.get().uri("/api/v1/reviews/{id}", id).with(MODERATOR)).hasStatusOk();
        assertThat(update(MODERATOR, id)).hasStatus(403);
        assertThat(mvc.delete().uri("/api/v1/reviews/{id}", id).with(MODERATOR)).hasStatus(403);

        assertThat(hide(DRIVER, id, true)).hasStatus(403);
        assertThat(hide(MODERATOR, id, true)).hasStatus(204);
        assertThat(mvc.get().uri(queue).with(MODERATOR)).bodyJson().extractingPath("$.items.length()").isEqualTo(0);
        assertThat(mvc.get().uri("/api/v1/reviews/received").with(DRIVER)).bodyText().doesNotContain("\"id\":" + id + ",");
        assertThat(update(RIDER, id)).hasStatus(409);
        assertThat(db.sql("select payload from outbox where topic = 'admin.action' and event_key = ?").param("review:" + id).query(String.class).list())
                .singleElement().asString().contains("review.hide", "Insult");
    }

    @Test
    void bothSidesRateEachOtherOnceAfterTheRide() throws Exception {
        assertThat(create(RIDER, 7, "4")).hasStatus(201);
        Number byDriver = id(create(DRIVER, 7, "5"));
        assertThat(create(DRIVER, 7, "5")).hasStatus(409);
        assertThat(create(as("7", "ROLE_DRIVER"), 8, "5")).hasStatus(422); // rider 7 is not driver 7
        assertThat(mvc.get().uri("/api/v1/reviews/{id}", byDriver).with(as("3", "ROLE_RIDER"))).hasStatus(404);
        assertThat(mvc.get().uri("/api/v1/reviews/{id}", byDriver).with(RIDER)).hasStatus(404);
        assertThat(mvc.get().uri("/api/v1/reviews").with(DRIVER)).bodyJson().extractingPath("$.length()").isEqualTo(1);
        assertThat(mvc.get().uri("/api/v1/reviews?bookingId=99999").with(DRIVER)).bodyText().isEqualTo("[]");
        when(bookingClient.booking(9L)).thenReturn(booking(9L, BookingStatus.IN_RIDE, 3L));
        assertThat(create(RIDER, 9, "5")).hasStatus(409);
    }

    @Test
    void theAverageFollowsEveryChange() throws Exception {
        when(bookingClient.booking(any())).thenAnswer(call -> booking(call.getArgument(0), BookingStatus.COMPLETED, 50L));
        try (var pool = Executors.newFixedThreadPool(5)) {
            List<Callable<Integer>> many = LongStream.range(100, 110).<Callable<Integer>>mapToObj(id -> () -> create(RIDER, id, id % 2 == 0 ? "5" : "4").getResponse().getStatus()).toList();
            assertThat(pool.invokeAll(many).stream().map(f -> f.resultNow())).containsOnly(201);
        }
        Number id = id(create(RIDER, 111, "4.5"));
        assertThat(lastRating()).contains("\"average\":4.5", "\"count\":11");
        db.sql("update review set rating = 1 where id = ?").param(id).update();
        assertThat(update(RIDER, id)).hasStatusOk(); // now 2
        assertThat(lastRating()).contains("\"average\":4.27");
        assertThat(hide(MODERATOR, id, true)).hasStatus(204);
        assertThat(lastRating()).contains("4.5", "\"count\":10");
        assertThat(hide(MODERATOR, id, false)).hasStatus(204);
        assertThat(lastRating()).contains("\"count\":11");
        assertThat(mvc.delete().uri("/api/v1/reviews/{id}", id).with(RIDER)).hasStatus(204);
        assertThat(lastRating()).contains("\"average\":4.5", "\"count\":10");
    }

    private String lastRating() {
        return db.sql("select payload from outbox where event_key = 'DRIVER-50' order by id desc limit 1").query(String.class).single();
    }
}
