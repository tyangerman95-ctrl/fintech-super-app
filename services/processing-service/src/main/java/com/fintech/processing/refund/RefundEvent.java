package com.fintech.processing.refund;

import com.fintech.processing.payment.Payment;
import java.util.UUID;

record RefundEvent(
        UUID refundId,
        UUID paymentId,
        UUID payerAccountId,
        UUID payeeAccountId,
        long amount,
        String currency,
        RefundStatus status,
        UUID ledgerTransactionId,
        String failureReason) {

    static RefundEvent from(Refund refund, Payment payment) {
        return new RefundEvent(refund.id(), payment.id(), payment.payerAccountId(), payment.payeeAccountId(),
                refund.amount(), refund.currency(), refund.status(), refund.ledgerTransactionId(),
                refund.failureReason());
    }
}
