package com.fintech.bank.statement;

import java.time.Instant;
import java.util.UUID;

public record StatementLineResponse(UUID entryId, StatementLineType type, String direction, long amount,
        String currency, String counterpartyName, String description, Instant postedAt) {
}
