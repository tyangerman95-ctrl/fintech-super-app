package com.fintech.marketplace.seller;

import com.fintech.marketplace.common.DomainException;
import org.springframework.http.HttpStatus;

class SellerAlreadyRegisteredException extends DomainException {

    SellerAlreadyRegisteredException() {
        super(HttpStatus.CONFLICT, "The user is already registered as a seller");
    }
}
