package com.fintech.assistant.conversation;

import com.fintech.assistant.common.DomainException;
import com.fintech.assistant.common.ErrorCode;
import org.springframework.http.HttpStatus;

class AssistantDisabledException extends DomainException {

    AssistantDisabledException() {
        super(HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.ASSISTANT_DISABLED, "The assistant is turned off");
    }
}
