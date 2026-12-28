package org.example.uberreviewservice;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.client.HttpClientErrorException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestDatabase.class)
class ReviewApiTest {

    @Autowired
    private MockMvcTester mvc;
    @MockitoBean
    private BookingClient bookingClient;

    private MvcTestResult create(long bookingId, String rating) {
        return mvc.post().uri("/api/v1/reviews").contentType(MediaType.APPLICATION_JSON)
                .content("{\"bookingId\":%d,\"content\":\"Good\",\"rating\":%s}".formatted(bookingId, rating)).exchange();
    }

    @Test
    void createReadUpdateDelete() throws Exception {
        MvcTestResult created = create(1, "4.5");
        assertThat(created).hasStatus(201);
        Number id = JsonPath.read(created.getResponse().getContentAsString(), "$.id");
        assertThat(mvc.put().uri("/api/v1/reviews/{id}", id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\":\"Bad\",\"rating\":2}")).hasStatusOk();
        assertThat(mvc.get().uri("/api/v1/reviews/{id}", id)).bodyJson().extractingPath("$.rating").isEqualTo(2.0);
        assertThat(mvc.delete().uri("/api/v1/reviews/{id}", id)).hasStatus(204);
        assertThat(mvc.get().uri("/api/v1/reviews/{id}", id)).hasStatus(404);
    }

    @Test
    void oneReviewPerBooking() {
        assertThat(create(2, "5")).hasStatus(201);
        assertThat(create(2, "5")).hasStatus(409);
    }

    @Test
    void checksTheRatingAndTheBooking() {
        assertThat(create(3, "6")).hasStatus(400).bodyJson().extractingPath("$.errors.rating").isNotNull();
        when(bookingClient.booking(4L)).thenThrow(HttpClientErrorException.create(HttpStatus.NOT_FOUND, "", null, null, null));
        assertThat(create(4, "5")).hasStatus(422);
    }
}
