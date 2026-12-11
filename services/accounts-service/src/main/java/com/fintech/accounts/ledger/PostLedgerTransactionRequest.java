package com.fintech.accounts.ledger;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.util.UUID;

public record PostLedgerTransactionRequest(
        @NotNull UUID debitAccountId,
        @NotNull UUID creditAccountId,
        @Positive long amount,
        @NotNull @Pattern(regexp = "[A-Z]{3}") String currency) {
}
