package com.fintech.marketplace.order;

import com.fintech.marketplace.common.DomainException;
import org.springframework.http.HttpStatus;

class OwnProductException extends DomainException {

    OwnProductException() {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "Sellers cannot buy their own products");
    }
}
