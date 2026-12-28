package org.example.uberreviewservice;

import com.example.contracts.BookingView;
import com.example.websupport.Caller;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/v1/reviews")
public class ReviewController {

    private static final String READ = "hasRole('RIDER') or hasRole('DRIVER') or hasAuthority('review:moderate')";

    private final ReviewService reviewService;
    private final BookingClient bookings;

    public ReviewController(ReviewService reviewService, BookingClient bookings) {
        this.reviewService = reviewService;
        this.bookings = bookings;
    }

    /** Both sides of a completed ride can rate the other one, once. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('RIDER') or hasRole('DRIVER')")
    public ReviewView create(Authentication caller, @Valid @RequestBody CreateReviewRequest request) {
        BookingView booking;
        try {
            booking = bookings.booking(request.bookingId());
        } catch (HttpClientErrorException.NotFound ex) {
            throw ReviewService.bookingNotFound(request.bookingId());
        }
        try {
            return reviewService.create(Caller.of(caller), request, booking);
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You already rated this ride.");
        }
    }

    @GetMapping
    @PreAuthorize(READ)
    public List<ReviewView> all(Authentication caller, @RequestParam(required = false) Long bookingId) {
        return reviewService.all(Caller.of(caller), bookingId);
    }

    @GetMapping("/{id}")
    @PreAuthorize(READ)
    public ReviewView get(Authentication caller, @PathVariable Long id) {
        return reviewService.get(Caller.of(caller), id);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('RIDER') or hasRole('DRIVER')")
    public ReviewView update(Authentication caller, @PathVariable Long id, @Valid @RequestBody UpdateReviewRequest request) {
        return reviewService.update(Caller.of(caller), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(READ)
    public void delete(Authentication caller, @PathVariable Long id) {
        reviewService.delete(Caller.of(caller), id);
    }
}
