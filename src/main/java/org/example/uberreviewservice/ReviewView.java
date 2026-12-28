package org.example.uberreviewservice;

import com.example.contracts.App;

import java.time.Instant;

public record ReviewView(Long id, Long bookingId, App author, Long riderId, Long driverId, String content, Double rating, Instant createdAt, Instant updatedAt) {
}
