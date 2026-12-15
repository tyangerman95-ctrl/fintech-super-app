package com.fintech.acquiring.cardpayment;

import com.fintech.acquiring.common.DomainException;
import org.springframework.http.HttpStatus;

class UnknownCardTokenException extends DomainException {

    UnknownCardTokenException() {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "Unknown card token");
    }
}
