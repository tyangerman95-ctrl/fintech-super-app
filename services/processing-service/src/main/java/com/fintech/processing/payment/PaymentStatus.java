package com.fintech.processing.payment;

public enum PaymentStatus {
    NEW,
    AUTHORIZED,
    CAPTURED,
    FAILED,
    COMPENSATING,
    COMPENSATED;

    public boolean isFinal() {
        return this == CAPTURED || this == FAILED || this == COMPENSATED;
    }
}
