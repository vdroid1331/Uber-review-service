package org.example.uberreviewservice;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class ReviewService {

    private final ReviewRepository reviews;
    private final BookingClient bookingClient;

    public ReviewService(ReviewRepository reviews, BookingClient bookingClient) {
        this.reviews = reviews;
        this.bookingClient = bookingClient;
    }

    public ReviewView create(CreateReviewRequest request) {
        try {
            bookingClient.booking(request.bookingId());
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "Booking " + request.bookingId() + " not found");
        }
        Review review = new Review();
        review.setBookingId(request.bookingId());
        review.setContent(request.content());
        review.setRating(request.rating());
        try {
            return view(reviews.save(review));
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This booking already has a review");
        }
    }

    public List<ReviewView> all() {
        return reviews.findAll().stream().map(ReviewService::view).toList();
    }

    public ReviewView get(Long id) {
        return view(find(id));
    }

    public ReviewView update(Long id, UpdateReviewRequest request) {
        Review review = find(id);
        review.setContent(request.content());
        review.setRating(request.rating());
        return view(reviews.save(review));
    }

    public void delete(Long id) {
        reviews.delete(find(id));
    }

    private Review find(Long id) {
        return reviews.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review " + id + " not found"));
    }

    private static ReviewView view(Review r) {
        return new ReviewView(r.getId(), r.getBookingId(), r.getContent(), r.getRating(), r.getCreatedAt(), r.getUpdatedAt());
    }
}
