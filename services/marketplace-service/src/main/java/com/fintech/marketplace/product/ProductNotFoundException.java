package com.fintech.marketplace.product;

import com.fintech.marketplace.common.DomainException;
import java.util.UUID;
import org.springframework.http.HttpStatus;

class ProductNotFoundException extends DomainException {

    ProductNotFoundException(UUID id) {
        super(HttpStatus.NOT_FOUND, "Product " + id + " not found");
    }
}
