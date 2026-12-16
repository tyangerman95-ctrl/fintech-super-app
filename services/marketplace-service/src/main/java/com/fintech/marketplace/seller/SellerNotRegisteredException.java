package com.fintech.marketplace.seller;

import com.fintech.marketplace.common.DomainException;
import com.fintech.marketplace.common.ErrorCode;
import org.springframework.http.HttpStatus;

class SellerNotRegisteredException extends DomainException {

    SellerNotRegisteredException() {
        super(HttpStatus.FORBIDDEN, ErrorCode.SELLER_NOT_REGISTERED, "Register as a seller first: POST /v1/sellers");
    }
}
