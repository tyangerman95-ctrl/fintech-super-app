package com.fintech.accounts.hold;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.util.UUID;

public record CreateHoldRequest(
        @NotNull UUID accountId,
        @Positive long amount,
        @NotNull @Pattern(regexp = "[A-Z]{3}") String currency) {
}
