package com.fintech.bank.statement;

import com.fintech.bank.common.ReadDataSourceConfiguration;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class StatementService {

    private final StatementRepository statements;

    StatementService(StatementRepository statements) {
        this.statements = statements;
    }

    @Transactional(transactionManager = ReadDataSourceConfiguration.TRANSACTION_MANAGER, readOnly = true)
    StatementPage statement(String userId, UUID accountId, UUID before, int limit) {
        if (!statements.isOwnedBy(accountId, userId)) {
            throw new StatementNotFoundException(accountId);
        }
        List<StatementLineResponse> lines = statements.findLines(accountId, before, limit);
        UUID nextBefore = lines.size() == limit ? lines.getLast().entryId() : null;
        return new StatementPage(accountId, lines, nextBefore);
    }
}
