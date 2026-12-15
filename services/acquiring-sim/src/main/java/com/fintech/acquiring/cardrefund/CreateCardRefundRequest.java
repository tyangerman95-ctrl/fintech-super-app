package com.fintech.acquiring.cardrefund;

import jakarta.validation.constraints.Positive;

public record CreateCardRefundRequest(@Positive long amount) {
}
