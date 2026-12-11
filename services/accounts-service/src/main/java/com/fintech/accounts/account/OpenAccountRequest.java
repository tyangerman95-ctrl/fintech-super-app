package com.fintech.accounts.account;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record OpenAccountRequest(
        @NotNull AccountType type,
        @NotNull @Pattern(regexp = "[A-Z]{3}") String currency) {
}
