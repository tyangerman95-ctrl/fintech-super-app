package com.fintech.processing.payment;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.util.UUID;

public record CreatePaymentRequest(
        @NotNull UUID payerAccountId,
        @NotNull UUID payeeAccountId,
        @Positive long amount,
        @NotNull @Pattern(regexp = "[A-Z]{3}") String currency) {
}
