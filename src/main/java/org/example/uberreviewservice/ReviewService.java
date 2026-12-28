package org.example.uberreviewservice;

import com.example.websupport.Caller;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class ReviewService {

    private static final String MODERATE = "review:moderate";

    private final ReviewRepository reviews;
    private final BookingClient bookingClient;

    public ReviewService(ReviewRepository reviews, BookingClient bookingClient) {
        this.reviews = reviews;
        this.bookingClient = bookingClient;
    }

    public ReviewView create(Long riderId, CreateReviewRequest request) {
        if (!isRiderOf(riderId, request.bookingId())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "Booking " + request.bookingId() + " not found");
        }
        Review review = new Review();
        review.setBookingId(request.bookingId());
        review.setRiderId(riderId);
        review.setContent(request.content());
        review.setRating(request.rating());
        try {
            return view(reviews.save(review));
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This booking already has a review");
        }
    }

    private boolean isRiderOf(Long riderId, Long bookingId) {
        try {
            return riderId.equals(bookingClient.booking(bookingId).riderId());
        } catch (HttpClientErrorException.NotFound ex) {
            return false;
        }
    }

    /** Riders see the reviews they wrote, moderators see all. */
    public List<ReviewView> all(Caller caller) {
        return (caller.has(MODERATE) ? reviews.findAll() : reviews.findByRiderId(caller.id())).stream().map(ReviewService::view).toList();
    }

    public ReviewView get(Caller caller, Long id) {
        return view(find(caller, id, true));
    }

    public ReviewView update(Caller caller, Long id, UpdateReviewRequest request) {
        Review review = find(caller, id, false);
        review.setContent(request.content());
        review.setRating(request.rating());
        return view(reviews.save(review));
    }

    public void delete(Caller caller, Long id) {
        reviews.delete(find(caller, id, true));
    }

    /** Someone else's review looks the same as one that does not exist. */
    private Review find(Caller caller, Long id, boolean moderatorsToo) {
        return reviews.findById(id).filter(r -> caller.is(r.getRiderId()) || moderatorsToo && caller.has(MODERATE)).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review " + id + " not found"));
    }

    private static ReviewView view(Review r) {
        return new ReviewView(r.getId(), r.getBookingId(), r.getRiderId(), r.getContent(), r.getRating(), r.getCreatedAt(), r.getUpdatedAt());
    }
}
