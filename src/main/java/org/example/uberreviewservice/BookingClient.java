package org.example.uberreviewservice;

import com.example.contracts.BookingView;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;

public interface BookingClient {

    @GetExchange("/api/v1/booking/{id}")
    BookingView booking(@PathVariable Long id);
}
