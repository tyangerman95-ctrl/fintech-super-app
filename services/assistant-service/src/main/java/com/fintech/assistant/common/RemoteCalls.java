package com.fintech.assistant.common;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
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
        Supplier<T> guarded = Retry.decorateSupplier(retries.retry(dependency),
                circuitBreakers.circuitBreaker(dependency).decorateSupplier(() -> translate(dependency, request)));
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
            throw switch (e.status()) {
                case 400, 403, 404, 422 -> new DependencyRejectedException(dependency, e.status(), codeOf(e));
                default -> new DependencyUnavailableException(
                        dependency + " call failed with status " + e.status(), e);
            };
        } catch (OAuth2AuthorizationException | RestClientException e) {
            throw new DependencyUnavailableException("Could not get a token for " + dependency, e);
        }
    }

    private String codeOf(FeignException e) {
        try {
            JsonNode code = jsonMapper.readTree(e.contentUTF8()).get("code");
            return code == null ? null : code.asString();
        } catch (RuntimeException unreadable) {
            return null;
        }
    }
}
