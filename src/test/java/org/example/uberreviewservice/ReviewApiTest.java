package org.example.uberreviewservice;

import com.example.contracts.BookingStatus;
import com.example.contracts.BookingView;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.client.HttpClientErrorException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

/** Every booking in these tests belongs to rider 7. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestDatabase.class)
class ReviewApiTest {

    private static final RequestPostProcessor RIDER = as("7", "ROLE_RIDER");
    private static final RequestPostProcessor OTHER_RIDER = as("8", "ROLE_RIDER");
    private static final RequestPostProcessor MODERATOR = as("900", "review:moderate");

    @Autowired
    private MockMvcTester mvc;
    @MockitoBean
    private BookingClient bookingClient;

    private static RequestPostProcessor as(String subject, String... authorities) {
        return jwt().jwt(token -> token.subject(subject)).authorities(AuthorityUtils.createAuthorityList(authorities));
    }

    @BeforeEach
    void bookings() {
        when(bookingClient.booking(any())).thenAnswer(call -> new BookingView(call.getArgument(0), BookingStatus.COMPLETED, 7L, 3L, null, null, null, 4));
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
        assertThat(mvc.get().uri("/api/v1/reviews").with(as("3", "ROLE_DRIVER"))).hasStatus(403);
    }

    @Test
    void moderatorsReadAndRemoveButDoNotRewrite() throws Exception {
        Number id = id(create(RIDER, 6, "1"));
        assertThat(mvc.get().uri("/api/v1/reviews/{id}", id).with(MODERATOR)).hasStatusOk();
        assertThat(update(MODERATOR, id)).hasStatus(403);
        assertThat(mvc.delete().uri("/api/v1/reviews/{id}", id).with(MODERATOR)).hasStatus(204);
    }
}
