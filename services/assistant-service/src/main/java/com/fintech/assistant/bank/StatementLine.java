package com.fintech.assistant.bank;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record StatementLine(String type, String direction, long amount, String currency,
        @Nullable String counterpartyName, Instant postedAt) {
}
