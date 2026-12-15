package com.fintech.marketplace.common;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import java.util.function.Supplier;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class RemoteCalls {

    private final CircuitBreakerRegistry circuitBreakers;
    private final RetryRegistry retries;
    private final JsonMapper jsonMapper;

    RemoteCalls(CircuitBreakerRegistry circuitBreakers, RetryRegistry retries, JsonMapper jsonMapper) {
        this.circuitBreakers = circuitBreakers;
        this.retries = retries;
        this.jsonMapper = jsonMapper;
    }

    public <T> T call(String dependency, Supplier<T> request) {
        CircuitBreaker circuitBreaker = circuitBreakers.circuitBreaker(dependency);
        Retry retry = retries.retry(dependency);
        Supplier<T> guarded = Retry.decorateSupplier(retry,
                CircuitBreaker.decorateSupplier(circuitBreaker, () -> translate(dependency, request)));
        try {
            return guarded.get();
        } catch (CallNotPermittedException e) {
            throw new DependencyUnavailableException("Circuit breaker for " + dependency + " is open", e);
        }
    }

    private <T> T translate(String dependency, Supplier<T> request) {
        try {
            return request.get();
        } catch (FeignException e) {
            throw classify(dependency, e);
        } catch (OAuth2AuthorizationException | RestClientException e) {
            throw new DependencyUnavailableException("Could not get a service token for " + dependency, e);
        }
    }

    private RuntimeException classify(String dependency, FeignException e) {
        return switch (e.status()) {
            case 400, 404, 422 -> new DependencyRejectedException(dependency, e.status(), detailOf(e));
            default -> new DependencyUnavailableException(
                    dependency + " call failed with status " + e.status(), e);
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
