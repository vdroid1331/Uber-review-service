package org.example.uberreviewservice;

import java.time.Instant;

public record ReviewView(Long id, Long bookingId, String content, Double rating, Instant createdAt, Instant updatedAt) {
}
