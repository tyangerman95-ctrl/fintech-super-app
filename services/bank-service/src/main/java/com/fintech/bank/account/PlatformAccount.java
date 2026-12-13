package com.fintech.bank.account;

import java.util.UUID;

public record PlatformAccount(UUID id, String currency, long balance, long availableBalance) {
}
