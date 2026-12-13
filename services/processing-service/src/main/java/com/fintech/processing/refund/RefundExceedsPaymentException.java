package com.fintech.processing.refund;

import com.fintech.processing.common.DomainException;
import java.util.UUID;
import org.springframework.http.HttpStatus;

class RefundExceedsPaymentException extends DomainException {

    RefundExceedsPaymentException(UUID paymentId, long refundable) {
        super(HttpStatus.UNPROCESSABLE_CONTENT,
                "Refund exceeds the refundable amount of payment " + paymentId + ": " + refundable);
    }
}
