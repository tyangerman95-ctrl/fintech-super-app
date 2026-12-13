package com.fintech.bank.account;

import com.fintech.bank.common.Headers;
import com.fintech.bank.common.ServiceTokenFeignConfiguration;
import java.util.UUID;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = AccountsClient.DEPENDENCY, url = "${accounts-service.url}",
        configuration = ServiceTokenFeignConfiguration.class)
interface AccountsApi {

    String IDEMPOTENCY_KEY = "Idempotency-Key";

    @PostMapping("/v1/accounts")
    PlatformAccount openAccount(
            @RequestHeader(IDEMPOTENCY_KEY) String idempotencyKey,
            @RequestHeader(Headers.ACTOR_ID) String actorId,
            @RequestBody OpenAccountBody body);

    @GetMapping("/v1/accounts/{id}")
    PlatformAccount getAccount(@PathVariable("id") UUID id);

    @PostMapping("/v1/ledger-transactions")
    PlatformLedgerTransaction postLedgerTransaction(
            @RequestHeader(IDEMPOTENCY_KEY) String idempotencyKey,
            @RequestHeader(Headers.ACTOR_ID) String actorId,
            @RequestBody LedgerTransactionBody body);

    record OpenAccountBody(String type, String currency) {
    }

    record LedgerTransactionBody(UUID debitAccountId, UUID creditAccountId, long amount, String currency) {
    }
}
