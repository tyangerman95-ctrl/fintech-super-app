package com.fintech.bank.transfer;

import com.fintech.bank.common.DomainException;
import org.springframework.http.HttpStatus;

class SelfTransferException extends DomainException {

    SelfTransferException() {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "A transfer by phone number must go to another client");
    }
}
