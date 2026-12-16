package com.fintech.bank.statement;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record StatementLineResponse(UUID entryId, StatementLineType type, String direction, long amount,
        String currency, @Nullable String counterpartyName, String description, Instant postedAt) {
}
