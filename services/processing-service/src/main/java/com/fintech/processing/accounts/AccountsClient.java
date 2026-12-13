package com.fintech.processing.accounts;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class AccountsClient {

    private static final String DEPENDENCY = "accounts";

    private final AccountsApi api;
    private final CircuitBreaker circuitBreaker;
    private final Retry retry;
    private final JsonMapper jsonMapper;

    AccountsClient(AccountsApi api, CircuitBreakerRegistry circuitBreakers, RetryRegistry retries,
            JsonMapper jsonMapper) {
        this.api = api;
        this.circuitBreaker = circuitBreakers.circuitBreaker(DEPENDENCY);
        this.retry = retries.retry(DEPENDENCY);
        this.jsonMapper = jsonMapper;
    }

    public AccountsHold createHold(String idempotencyKey, String actorId, UUID accountId, long amount,
            String currency) {
        return call(() -> api.createHold(idempotencyKey, actorId,
                new AccountsApi.CreateHoldBody(accountId, amount, currency)));
    }

    public AccountsHold captureHold(String idempotencyKey, String actorId, UUID holdId, UUID creditAccountId) {
        return call(() -> api.captureHold(idempotencyKey, actorId, holdId,
                new AccountsApi.CaptureHoldBody(creditAccountId)));
    }

    public AccountsHold releaseHold(String idempotencyKey, String actorId, UUID holdId) {
        return call(() -> api.releaseHold(idempotencyKey, actorId, holdId));
    }

    public AccountsHold getHold(UUID holdId) {
        return call(() -> api.getHold(holdId));
    }

    public AccountsLedgerTransaction postLedgerTransaction(String idempotencyKey, String actorId,
            UUID debitAccountId, UUID creditAccountId, long amount, String currency) {
        return call(() -> api.postLedgerTransaction(idempotencyKey, actorId,
                new AccountsApi.LedgerTransactionBody(debitAccountId, creditAccountId, amount, currency)));
    }

    private <T> T call(Supplier<T> request) {
        Supplier<T> guarded = Retry.decorateSupplier(retry,
                CircuitBreaker.decorateSupplier(circuitBreaker, () -> translate(request)));
        try {
            return guarded.get();
        } catch (CallNotPermittedException e) {
            throw new AccountsUnavailableException("Circuit breaker for accounts-service is open", e);
        }
    }

    private <T> T translate(Supplier<T> request) {
        try {
            return request.get();
        } catch (FeignException e) {
            throw classify(e);
        } catch (OAuth2AuthorizationException | RestClientException e) {
            throw new AccountsUnavailableException("Could not get a service token: " + e.getMessage(), e);
        }
    }

    private AccountsException classify(FeignException e) {
        return switch (e.status()) {
            case 400, 404, 422 -> new AccountsRejectedException(e.status(), detailOf(e));
            case 409 -> new AccountsConflictException(detailOf(e));
            default -> new AccountsUnavailableException(
                    "accounts-service call failed with status " + e.status() + ": " + e.getMessage(), e);
        };
    }

    private String detailOf(FeignException e) {
        try {
            JsonNode detail = jsonMapper.readTree(e.contentUTF8()).get("detail");
            return detail == null ? e.getMessage() : detail.asString();
        } catch (RuntimeException parseFailure) {
            return e.getMessage();
        }
    }
}
