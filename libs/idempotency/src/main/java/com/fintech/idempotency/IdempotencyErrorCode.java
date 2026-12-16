package com.fintech.idempotency;

public enum IdempotencyErrorCode {
    IDEMPOTENCY_KEY_INVALID,
    IDEMPOTENCY_KEY_REUSED,
    REQUEST_IN_PROGRESS
}
