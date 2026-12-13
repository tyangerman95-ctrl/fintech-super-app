package com.fintech.processing.payment;

import com.fintech.processing.common.DomainException;
import java.util.UUID;
import org.springframework.http.HttpStatus;

public class PaymentNotFoundException extends DomainException {

    public PaymentNotFoundException(UUID id) {
        super(HttpStatus.NOT_FOUND, "Payment " + id + " not found");
    }
}
