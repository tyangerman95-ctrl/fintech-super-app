package com.fintech.assistant.model;

import com.fintech.assistant.common.DomainException;
import com.fintech.assistant.common.ErrorCode;
import org.springframework.http.HttpStatus;

class AnswerBlockedException extends DomainException {

    AnswerBlockedException() {
        super(HttpStatus.UNPROCESSABLE_CONTENT, ErrorCode.ANSWER_BLOCKED, "The model refused to answer");
    }
}
