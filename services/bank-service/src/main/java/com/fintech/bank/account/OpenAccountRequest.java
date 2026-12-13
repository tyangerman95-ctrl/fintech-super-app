package com.fintech.bank.account;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record OpenAccountRequest(@NotNull @Pattern(regexp = "[A-Z]{3}") String currency) {
}
