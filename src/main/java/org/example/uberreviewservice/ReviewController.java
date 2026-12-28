package org.example.uberreviewservice;

import com.example.websupport.Caller;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/reviews")
public class ReviewController {

    private static final String READ = "hasRole('RIDER') or hasAuthority('review:moderate')";

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('RIDER')")
    public ReviewView create(Authentication caller, @Valid @RequestBody CreateReviewRequest request) {
        return reviewService.create(Caller.of(caller).id(), request);
    }

    @GetMapping
    @PreAuthorize(READ)
    public List<ReviewView> all(Authentication caller) {
        return reviewService.all(Caller.of(caller));
    }

    @GetMapping("/{id}")
    @PreAuthorize(READ)
    public ReviewView get(Authentication caller, @PathVariable Long id) {
        return reviewService.get(Caller.of(caller), id);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('RIDER')")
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
