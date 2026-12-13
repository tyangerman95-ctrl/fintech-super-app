package com.fintech.bank.statement;

import java.util.List;
import java.util.UUID;

public record StatementPage(UUID accountId, List<StatementLineResponse> lines, UUID nextBefore) {
}
