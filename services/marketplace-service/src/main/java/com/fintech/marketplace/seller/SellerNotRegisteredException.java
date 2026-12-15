package com.fintech.marketplace.seller;

import com.fintech.marketplace.common.DomainException;
import org.springframework.http.HttpStatus;

class SellerNotRegisteredException extends DomainException {

    SellerNotRegisteredException() {
        super(HttpStatus.FORBIDDEN, "Register as a seller first: POST /v1/sellers");
    }
}
