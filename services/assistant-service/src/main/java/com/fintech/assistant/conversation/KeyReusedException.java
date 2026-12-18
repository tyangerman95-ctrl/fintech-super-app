package com.fintech.assistant.conversation;

import com.fintech.assistant.common.DomainException;
import com.fintech.assistant.common.ErrorCode;
import org.springframework.http.HttpStatus;

class KeyReusedException extends DomainException {

    KeyReusedException() {
        super(HttpStatus.UNPROCESSABLE_CONTENT, ErrorCode.IDEMPOTENCY_KEY_REUSED,
                "Idempotency-Key was already used for another question");
    }
}
