package com.fintech.acquiring.cardpayment;

import java.time.Instant;
import java.util.UUID;

public record CardPayment(
        UUID id,
        String merchantId,
        String merchantReference,
        String cardToken,
        long amount,
        String currency,
        CardPaymentStatus status,
        String declineReason,
        Instant settlesAt,
        long refundedAmount,
        Instant createdAt) {

    public long refundableAmount() {
        return amount - refundedAmount;
    }

    boolean sameAs(CreateCardPaymentRequest request) {
        return cardToken.equals(request.cardToken()) && amount == request.amount()
                && currency.equals(request.currency());
    }
}
