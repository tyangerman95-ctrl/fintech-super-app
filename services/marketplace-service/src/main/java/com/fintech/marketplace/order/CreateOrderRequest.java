package com.fintech.marketplace.order;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateOrderRequest(
        @NotNull UUID productId,
        @Positive @Max(1000) int quantity,
        @NotBlank @Size(max = 50) String cardToken) {
}
