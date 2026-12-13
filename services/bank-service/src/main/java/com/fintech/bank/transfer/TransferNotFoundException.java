package com.fintech.bank.transfer;

import com.fintech.bank.common.DomainException;
import java.util.UUID;
import org.springframework.http.HttpStatus;

class TransferNotFoundException extends DomainException {

    TransferNotFoundException(UUID id) {
        super(HttpStatus.NOT_FOUND, "Transfer " + id + " not found");
    }
}
