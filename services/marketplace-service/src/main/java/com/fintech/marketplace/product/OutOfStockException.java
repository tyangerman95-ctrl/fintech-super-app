package com.fintech.marketplace.product;

import com.fintech.marketplace.common.DomainException;
import com.fintech.marketplace.common.ErrorCode;
import java.util.UUID;
import org.springframework.http.HttpStatus;

class OutOfStockException extends DomainException {

    OutOfStockException(UUID productId) {
        super(HttpStatus.CONFLICT, ErrorCode.OUT_OF_STOCK, "Not enough stock of product " + productId);
    }
}
