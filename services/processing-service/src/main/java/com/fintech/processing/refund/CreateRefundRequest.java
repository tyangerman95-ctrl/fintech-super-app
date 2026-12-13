package com.fintech.processing.refund;

import jakarta.validation.constraints.Positive;

public record CreateRefundRequest(@Positive long amount) {
}
