package com.fintech.bank.statement;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class StatementController {

    private final StatementService statements;

    StatementController(StatementService statements) {
        this.statements = statements;
    }

    @GetMapping("/v1/accounts/{accountId}/statement")
    StatementPage statement(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID accountId,
            @RequestParam(required = false) UUID before,
            @RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit) {
        return statements.statement(jwt.getSubject(), accountId, before, limit);
    }

    @GetMapping("/v1/accounts/{accountId}/statement/summary")
    StatementSummary summary(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID accountId,
            @RequestParam Instant from,
            @RequestParam Instant to,
            @RequestParam(defaultValue = "5") @Min(0) @Max(1000) int counterparties) {
        return statements.summary(jwt.getSubject(), accountId, from, to, counterparties);
    }
}
