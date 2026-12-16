package com.fintech.marketplace.seller;

import com.fintech.marketplace.common.DomainException;
import com.fintech.marketplace.common.ErrorCode;
import java.util.UUID;
import org.springframework.http.HttpStatus;

class InvalidPayoutAccountException extends DomainException {

    InvalidPayoutAccountException(UUID accountId) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, ErrorCode.INVALID_PAYOUT_ACCOUNT,
                "Account " + accountId + " cannot receive payouts");
    }
}
