package com.fintech.acquiring.cardpayment;

import java.time.Instant;
import java.util.UUID;

public record CardPaymentResponse(
        UUID id,
        String merchantReference,
        long amount,
        String currency,
        CardPaymentStatus status,
        String declineReason,
        long refundedAmount,
        Instant createdAt) {

    static CardPaymentResponse from(CardPayment payment) {
        return new CardPaymentResponse(payment.id(), payment.merchantReference(), payment.amount(),
                payment.currency(), payment.status(), payment.declineReason(), payment.refundedAmount(),
                payment.createdAt());
    }
}
