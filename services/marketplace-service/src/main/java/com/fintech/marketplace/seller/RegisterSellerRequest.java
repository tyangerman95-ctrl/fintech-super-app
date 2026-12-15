package com.fintech.marketplace.seller;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record RegisterSellerRequest(
        @NotBlank @Size(max = 100) String shopName,
        @NotNull UUID payoutAccountId) {
}
