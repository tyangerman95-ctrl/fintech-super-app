package com.fintech.assistant.model;

import com.fintech.assistant.common.DomainException;
import com.fintech.assistant.common.ErrorCode;
import org.springframework.http.HttpStatus;

public class AssistantUnavailableException extends DomainException {

    public AssistantUnavailableException(String message) {
        super(HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.ASSISTANT_UNAVAILABLE, message);
    }
}
