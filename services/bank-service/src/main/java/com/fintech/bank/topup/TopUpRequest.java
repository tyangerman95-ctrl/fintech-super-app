package com.fintech.bank.topup;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;

public record TopUpRequest(@Positive @Max(100_000_000) long amount) {
}
