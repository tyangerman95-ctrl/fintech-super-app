package com.fintech.processing.refund;

import com.fintech.processing.common.DomainException;
import com.fintech.processing.payment.PaymentStatus;
import java.util.UUID;
import org.springframework.http.HttpStatus;

class PaymentNotRefundableException extends DomainException {

    PaymentNotRefundableException(UUID paymentId, PaymentStatus status) {
        super(HttpStatus.CONFLICT, "Payment " + paymentId + " is " + status + "; only CAPTURED payments can be refunded");
    }
}
