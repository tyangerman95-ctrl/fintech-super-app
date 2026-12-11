package com.fintech.accounts.hold;

import com.fintech.accounts.common.DomainException;
import java.util.UUID;
import org.springframework.http.HttpStatus;

public class HoldNotActiveException extends DomainException {

    public HoldNotActiveException(UUID id, HoldStatus status) {
        super(HttpStatus.CONFLICT, "Hold " + id + " is " + status + ", not ACTIVE");
    }
}
