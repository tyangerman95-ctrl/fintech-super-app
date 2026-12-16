package com.fintech.bank.recipient;

import com.fintech.bank.common.DomainException;
import com.fintech.bank.common.ErrorCode;
import org.springframework.http.HttpStatus;

public class RecipientNotFoundException extends DomainException {

    public RecipientNotFoundException() {
        super(HttpStatus.NOT_FOUND, ErrorCode.RECIPIENT_NOT_FOUND,
                "No bank client with an account in this currency has this phone number");
    }
}
