package com.fintech.acquiring.cardpayment;

import com.fintech.acquiring.common.DomainException;
import org.springframework.http.HttpStatus;

class MerchantReferenceReusedException extends DomainException {

    MerchantReferenceReusedException(String merchantReference) {
        super(HttpStatus.UNPROCESSABLE_CONTENT,
                "Merchant reference " + merchantReference + " was used for another card payment");
    }
}
