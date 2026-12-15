package com.fintech.acquiring.cardrefund;

import com.fintech.acquiring.cardpayment.CardPayment;
import com.fintech.acquiring.common.DomainException;
import org.springframework.http.HttpStatus;

class CardPaymentNotRefundableException extends DomainException {

    CardPaymentNotRefundableException(CardPayment payment) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "Card payment " + payment.id() + " is " + payment.status()
                + ", refundable amount is " + payment.refundableAmount());
    }
}
