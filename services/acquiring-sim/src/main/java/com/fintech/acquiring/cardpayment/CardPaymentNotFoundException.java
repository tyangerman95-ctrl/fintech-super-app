package com.fintech.acquiring.cardpayment;

import com.fintech.acquiring.common.DomainException;
import java.util.UUID;
import org.springframework.http.HttpStatus;

public class CardPaymentNotFoundException extends DomainException {

    public CardPaymentNotFoundException(UUID id) {
        super(HttpStatus.NOT_FOUND, "Card payment " + id + " not found");
    }
}
