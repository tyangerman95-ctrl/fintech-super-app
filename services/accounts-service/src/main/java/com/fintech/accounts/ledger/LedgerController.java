package com.fintech.accounts.ledger;

import com.fintech.accounts.common.Audit;
import com.fintech.accounts.common.Headers;
import com.fintech.idempotency.IdempotentExecutor;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LedgerController {

    private final LedgerService ledger;
    private final IdempotentExecutor idempotent;

    public LedgerController(LedgerService ledger, IdempotentExecutor idempotent) {
        this.ledger = ledger;
        this.idempotent = idempotent;
    }

    @PostMapping("/v1/ledger-transactions")
    public ResponseEntity<LedgerTransactionResponse> post(
            @RequestHeader(IdempotentExecutor.HEADER) String idempotencyKey,
            @RequestHeader(Headers.ACTOR_ID) String actorId,
            @Valid @RequestBody PostLedgerTransactionRequest request) {
        LedgerTransactionResponse response = idempotent.execute(idempotencyKey, request,
                LedgerTransactionResponse.class, () -> ledger.post(request, new Audit(idempotencyKey, actorId)));
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/v1/accounts/{accountId}/entries")
    public List<EntryResponse> entries(
            @PathVariable UUID accountId,
            @RequestParam(required = false) UUID before,
            @RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit) {
        return ledger.entries(accountId, before, limit);
    }
}
