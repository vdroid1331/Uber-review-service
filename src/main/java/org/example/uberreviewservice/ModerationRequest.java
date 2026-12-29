package org.example.uberreviewservice;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ModerationRequest(@NotNull Boolean hidden, @NotBlank @Size(max = 500) String note) {
}
