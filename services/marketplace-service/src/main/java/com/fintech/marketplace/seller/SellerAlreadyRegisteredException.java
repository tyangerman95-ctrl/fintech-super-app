package com.fintech.marketplace.seller;

import com.fintech.marketplace.common.DomainException;
import com.fintech.marketplace.common.ErrorCode;
import org.springframework.http.HttpStatus;

class SellerAlreadyRegisteredException extends DomainException {

    SellerAlreadyRegisteredException() {
        super(HttpStatus.CONFLICT, ErrorCode.SELLER_ALREADY_REGISTERED, "The user is already registered as a seller");
    }
}
