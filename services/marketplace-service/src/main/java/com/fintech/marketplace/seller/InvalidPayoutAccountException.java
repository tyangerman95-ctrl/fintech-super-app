package com.fintech.marketplace.seller;

import com.fintech.marketplace.common.DomainException;
import java.util.UUID;
import org.springframework.http.HttpStatus;

class InvalidPayoutAccountException extends DomainException {

    InvalidPayoutAccountException(UUID accountId) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "Account " + accountId + " cannot receive payouts");
    }
}
