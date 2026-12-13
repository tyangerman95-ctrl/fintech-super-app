package com.fintech.processing;

import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fintech.processing.accounts.AccountsClient;
import com.fintech.processing.accounts.AccountsUnavailableException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CircuitBreakerTest extends ProcessingIntegrationTest {

    @Autowired
    AccountsClient accounts;

    @Test
    void stopsCallingAccountsServiceWhileItKeepsFailing() {
        UUID holdId = UUID.randomUUID();
        ACCOUNTS.stubFor(get(urlEqualTo("/v1/holds/" + holdId))
                .willReturn(problem(500, "Boom")));

        for (int call = 0; call < 10; call++) {
            assertThatThrownBy(() -> accounts.getHold(holdId)).isInstanceOf(AccountsUnavailableException.class);
        }
        int requestsWhenOpened = ACCOUNTS.findAll(getRequestedFor(urlEqualTo("/v1/holds/" + holdId))).size();

        assertThat(circuitBreakers.circuitBreaker("accounts").getState()).isEqualTo(CircuitBreaker.State.OPEN);
        assertThatThrownBy(() -> accounts.getHold(holdId)).isInstanceOf(AccountsUnavailableException.class)
                .hasMessageContaining("open");
        assertThat(ACCOUNTS.findAll(getRequestedFor(urlEqualTo("/v1/holds/" + holdId)))).hasSize(requestsWhenOpened);
    }
}
