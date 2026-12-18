package com.fintech.assistant.model;

import com.fintech.assistant.common.DomainException;
import com.fintech.assistant.common.ErrorCode;
import org.springframework.http.HttpStatus;

public class ModelQuotaExceededException extends DomainException {

    ModelQuotaExceededException() {
        super(HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.ASSISTANT_BUSY, "The quota of the model is used up");
    }
}
