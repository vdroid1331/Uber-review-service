package org.example.uberreviewservice;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateReviewRequest(
        @NotNull Long bookingId,
        @NotBlank @Size(max = 255) String content,
        @NotNull @DecimalMin("1") @DecimalMax("5") Double rating) {
}
