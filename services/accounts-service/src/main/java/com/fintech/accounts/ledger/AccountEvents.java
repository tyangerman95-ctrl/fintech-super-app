package com.fintech.accounts.ledger;

import com.fintech.outbox.OutboxWriter;
import org.springframework.stereotype.Component;

@Component
class AccountEvents {

    static final String TOPIC = "accounts.v1";
    static final String ENTRY_POSTED = "EntryPosted";

    private final OutboxWriter outbox;

    AccountEvents(OutboxWriter outbox) {
        this.outbox = outbox;
    }

    void entryPosted(EntryPostedEvent event) {
        outbox.append(TOPIC, event.accountId().toString(), ENTRY_POSTED, event);
    }
}
