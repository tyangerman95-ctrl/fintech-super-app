package com.fintech.assistant.conversation;

import com.fintech.assistant.common.DomainException;
import com.fintech.assistant.common.ErrorCode;
import org.springframework.http.HttpStatus;

class QuestionInProgressException extends DomainException {

    QuestionInProgressException() {
        super(HttpStatus.CONFLICT, ErrorCode.REQUEST_IN_PROGRESS, "This question is being answered");
    }
}
