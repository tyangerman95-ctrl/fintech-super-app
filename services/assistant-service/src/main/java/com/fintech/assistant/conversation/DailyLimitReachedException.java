package com.fintech.assistant.conversation;

import com.fintech.assistant.common.DomainException;
import com.fintech.assistant.common.ErrorCode;
import org.springframework.http.HttpStatus;

class DailyLimitReachedException extends DomainException {

    DailyLimitReachedException() {
        super(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.DAILY_LIMIT_REACHED, "No questions left for today");
    }
}
