package com.fintech.marketplace.product;

import com.fintech.marketplace.common.DomainException;
import java.util.UUID;
import org.springframework.http.HttpStatus;

class OutOfStockException extends DomainException {

    OutOfStockException(UUID productId) {
        super(HttpStatus.CONFLICT, "Not enough stock of product " + productId);
    }
}
