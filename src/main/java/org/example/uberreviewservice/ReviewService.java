package org.example.uberreviewservice;

import com.example.contracts.App;
import com.example.contracts.BookingStatus;
import com.example.contracts.BookingView;
import com.example.websupport.Caller;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class ReviewService {

    private static final String MODERATE = "review:moderate";

    private final ReviewRepository reviews;
    private final Ratings ratings;

    public ReviewService(ReviewRepository reviews, Ratings ratings) {
        this.reviews = reviews;
        this.ratings = ratings;
    }

    /** {@code booking} was loaded before, so the transaction does not wait for the booking service. */
    public ReviewView create(Caller caller, CreateReviewRequest request, BookingView booking) {
        App author = caller.has("ROLE_DRIVER") ? App.DRIVER : App.RIDER;
        if (!caller.is(author == App.DRIVER ? booking.driverId() : booking.riderId())) {
            throw bookingNotFound(request.bookingId());
        }
        if (booking.bookingStatus() != BookingStatus.COMPLETED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only a completed ride can be rated.");
        }
        Review review = new Review();
        review.setBookingId(booking.bookingId());
        review.setAuthor(author);
        review.setRiderId(booking.riderId());
        review.setDriverId(booking.driverId());
        review.setContent(request.content());
        review.setRating(request.rating());
        return saved(review);
    }

    static ResponseStatusException bookingNotFound(Long id) {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "Booking " + id + " not found");
    }

    /** What the caller wrote. */
    @Transactional(readOnly = true)
    public List<ReviewView> all(Caller caller, Long bookingId) {
        List<Review> found = caller.has("ROLE_DRIVER") ? reviews.findByAuthorAndDriverId(App.DRIVER, caller.id()) : reviews.findByAuthorAndRiderId(App.RIDER, caller.id());
        return found.stream().filter(review -> bookingId == null || bookingId.equals(review.getBookingId())).map(ReviewService::view).toList();
    }

    @Transactional(readOnly = true)
    public ReviewView get(Caller caller, Long id) {
        return view(find(caller, id, true));
    }

    public ReviewView update(Caller caller, Long id, UpdateReviewRequest request) {
        Review review = find(caller, id, false);
        if (review.isHidden()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A moderator has hidden this review.");
        }
        review.setContent(request.content());
        review.setRating(request.rating());
        return saved(review);
    }

    public void delete(Caller caller, Long id) {
        Review review = find(caller, id, false);
        reviews.delete(review);
        reviews.flush();
        ratings.update(review);
    }

    private ReviewView saved(Review review) {
        Review saved = reviews.saveAndFlush(review);
        ratings.update(saved);
        return view(saved);
    }

    /** Someone else's review looks the same as one that does not exist. */
    private Review find(Caller caller, Long id, boolean moderatorsToo) {
        return reviews.findById(id).filter(r -> isAuthor(caller, r) || moderatorsToo && caller.has(MODERATE)).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review " + id + " not found"));
    }

    private static boolean isAuthor(Caller caller, Review review) {
        return review.getAuthor() == App.DRIVER ? caller.has("ROLE_DRIVER") && caller.is(review.getDriverId())
                : caller.has("ROLE_RIDER") && caller.is(review.getRiderId());
    }

    private static ReviewView view(Review r) {
        return new ReviewView(r.getId(), r.getBookingId(), r.getAuthor(), r.getRiderId(), r.getDriverId(), r.getContent(), r.getRating(), r.getCreatedAt(), r.getUpdatedAt());
    }
}
