package com.fintech.assistant.bank;

import java.util.UUID;

public record BankAccount(UUID id, String currency, long balance, long availableBalance) {
}
