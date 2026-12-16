package com.fintech.bank.statement;

import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record StatementPage(UUID accountId, List<StatementLineResponse> lines, @Nullable UUID nextBefore) {
}
