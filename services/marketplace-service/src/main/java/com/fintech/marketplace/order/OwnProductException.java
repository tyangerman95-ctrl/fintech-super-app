package com.fintech.marketplace.order;

import com.fintech.marketplace.common.DomainException;
import com.fintech.marketplace.common.ErrorCode;
import org.springframework.http.HttpStatus;

class OwnProductException extends DomainException {

    OwnProductException() {
        super(HttpStatus.UNPROCESSABLE_CONTENT, ErrorCode.OWN_PRODUCT, "Sellers cannot buy their own products");
    }
}
