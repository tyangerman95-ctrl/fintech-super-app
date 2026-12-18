package com.fintech.bank.statement;

import com.fintech.bank.common.ReadDataSourceConfiguration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class StatementService {

    private static final int TOP_COUNTERPARTIES = 5;

    private final StatementRepository statements;

    StatementService(StatementRepository statements) {
        this.statements = statements;
    }

    @Transactional(transactionManager = ReadDataSourceConfiguration.TRANSACTION_MANAGER, readOnly = true)
    StatementPage statement(String userId, UUID accountId, UUID before, int limit) {
        requireOwner(userId, accountId);
        List<StatementLineResponse> lines = statements.findLines(accountId, before, limit);
        UUID nextBefore = lines.size() == limit ? lines.getLast().entryId() : null;
        return new StatementPage(accountId, lines, nextBefore);
    }

    @Transactional(transactionManager = ReadDataSourceConfiguration.TRANSACTION_MANAGER, readOnly = true)
    StatementSummary summary(String userId, UUID accountId, Instant from, Instant to) {
        requireOwner(userId, accountId);
        return new StatementSummary(accountId, from, to, statements.currencyOf(accountId),
                statements.totalsByType(accountId, from, to),
                statements.topCounterparties(accountId, from, to, TOP_COUNTERPARTIES));
    }

    private void requireOwner(String userId, UUID accountId) {
        if (!statements.isOwnedBy(accountId, userId)) {
            throw new StatementNotFoundException(accountId);
        }
    }
}
