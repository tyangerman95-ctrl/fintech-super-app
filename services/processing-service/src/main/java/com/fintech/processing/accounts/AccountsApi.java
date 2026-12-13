package com.fintech.processing.accounts;

import com.fintech.processing.common.Headers;
import java.util.UUID;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "accounts", url = "${accounts-service.url}",
        configuration = AccountsClientConfiguration.class)
interface AccountsApi {

    String IDEMPOTENCY_KEY = "Idempotency-Key";

    @PostMapping("/v1/holds")
    AccountsHold createHold(
            @RequestHeader(IDEMPOTENCY_KEY) String idempotencyKey,
            @RequestHeader(Headers.ACTOR_ID) String actorId,
            @RequestBody CreateHoldBody body);

    @PostMapping("/v1/holds/{id}/capture")
    AccountsHold captureHold(
            @RequestHeader(IDEMPOTENCY_KEY) String idempotencyKey,
            @RequestHeader(Headers.ACTOR_ID) String actorId,
            @PathVariable("id") UUID holdId,
            @RequestBody CaptureHoldBody body);

    @PostMapping("/v1/holds/{id}/release")
    AccountsHold releaseHold(
            @RequestHeader(IDEMPOTENCY_KEY) String idempotencyKey,
            @RequestHeader(Headers.ACTOR_ID) String actorId,
            @PathVariable("id") UUID holdId);

    @GetMapping("/v1/holds/{id}")
    AccountsHold getHold(@PathVariable("id") UUID holdId);

    @PostMapping("/v1/ledger-transactions")
    AccountsLedgerTransaction postLedgerTransaction(
            @RequestHeader(IDEMPOTENCY_KEY) String idempotencyKey,
            @RequestHeader(Headers.ACTOR_ID) String actorId,
            @RequestBody LedgerTransactionBody body);

    record CreateHoldBody(UUID accountId, long amount, String currency) {
    }

    record CaptureHoldBody(UUID creditAccountId) {
    }

    record LedgerTransactionBody(UUID debitAccountId, UUID creditAccountId, long amount, String currency) {
    }
}
