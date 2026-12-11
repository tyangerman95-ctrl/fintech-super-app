package com.fintech.accounts.hold;

import com.fintech.accounts.common.DomainException;
import java.util.UUID;
import org.springframework.http.HttpStatus;

public class HoldNotFoundException extends DomainException {

    public HoldNotFoundException(UUID id) {
        super(HttpStatus.NOT_FOUND, "Hold " + id + " not found");
    }
}
