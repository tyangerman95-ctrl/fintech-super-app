package com.fintech.marketplace.order;

import com.fintech.marketplace.common.DomainException;
import com.fintech.marketplace.common.ErrorCode;
import java.util.UUID;
import org.springframework.http.HttpStatus;

class OrderNotFoundException extends DomainException {

    OrderNotFoundException(UUID id) {
        super(HttpStatus.NOT_FOUND, ErrorCode.ORDER_NOT_FOUND, "Order " + id + " not found");
    }
}
