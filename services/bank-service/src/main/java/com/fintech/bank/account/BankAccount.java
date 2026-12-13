package com.fintech.bank.account;

import java.time.Instant;
import java.util.UUID;

public record BankAccount(UUID id, UUID clientId, String currency, Instant openedAt) {
}
