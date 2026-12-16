package com.fintech.marketplace.product;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record CreateProductRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 2000) @Nullable String description,
        @Positive @Max(1_000_000_000_000L) long price,
        @Positive @Max(1_000_000) int stock) {
}
