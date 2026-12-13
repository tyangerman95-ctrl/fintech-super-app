package com.fintech.processing.payment;

import com.fintech.processing.common.DomainException;
import org.springframework.http.HttpStatus;

class SameAccountException extends DomainException {

    SameAccountException() {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "Payer and payee accounts must differ");
    }
}
