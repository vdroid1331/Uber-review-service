package org.example.uberreviewservice;

/** What the rated person sees: not who wrote it, nor about which ride. */
public record ReceivedReview(Long id, String content, Double rating, boolean reported) {
}
