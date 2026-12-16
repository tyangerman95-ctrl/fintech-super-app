package com.fintech.bank.transfer;

import com.fintech.bank.common.DomainException;
import com.fintech.bank.common.ErrorCode;
import java.util.UUID;
import org.springframework.http.HttpStatus;

class TransferNotFoundException extends DomainException {

    TransferNotFoundException(UUID id) {
        super(HttpStatus.NOT_FOUND, ErrorCode.TRANSFER_NOT_FOUND, "Transfer " + id + " not found");
    }
}
