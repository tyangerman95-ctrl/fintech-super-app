package com.fintech.processing.refund;

import com.fintech.processing.common.DomainException;
import java.util.UUID;
import org.springframework.http.HttpStatus;

class RefundNotFoundException extends DomainException {

    RefundNotFoundException(UUID id) {
        super(HttpStatus.NOT_FOUND, "Refund " + id + " not found");
    }
}
