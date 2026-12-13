package com.fintech.bank;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import com.fintech.bank.common.IdempotencyKeys;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AccountTest extends BankIntegrationTest {

    @Test
    void opensCustomerAccountInAccountsPlatform() {
        User alice = onboarded("Alice", "Smith");

        UUID accountId = openAccount(alice);

        ACCOUNTS.verify(postRequestedFor(urlEqualTo("/v1/accounts"))
                .withHeader("Authorization", equalTo("Bearer " + SERVICE_TOKEN))
                .withHeader("X-Actor-Id", equalTo(alice.id()))
                .withRequestBody(matchingJsonPath("$.type", equalTo("CUSTOMER")))
                .withRequestBody(matchingJsonPath("$.currency", equalTo(CURRENCY))));
        stubBalance(accountId, 25_000);
        ApiResponse accounts = getJson(alice, "/v1/accounts");
        assertThat(accounts.status()).isEqualTo(200);
        assertThat(accounts.body()).hasSize(1);
        assertThat(accounts.body().get(0).get("id").asString()).isEqualTo(accountId.toString());
        assertThat(accounts.body().get(0).get("availableBalance").asLong()).isEqualTo(25_000);
    }

    @Test
    void accountOfAnotherClientIsNotVisible() {
        User alice = onboarded("Alice", "Smith");
        User bob = onboarded("Bob", "Brown");
        UUID alicesAccount = openAccount(alice);
        stubBalance(alicesAccount, 0);

        assertThat(getJson(alice, "/v1/accounts/" + alicesAccount).status()).isEqualTo(200);
        assertThat(getJson(bob, "/v1/accounts/" + alicesAccount).status()).isEqualTo(404);
        assertThat(getJson(bob, "/v1/accounts/" + alicesAccount + "/statement").status()).isEqualTo(404);
    }

    @Test
    void retryAfterPlatformOutageUsesSameDownstreamKey() {
        User alice = onboarded("Alice", "Smith");
        String key = UUID.randomUUID().toString();
        String downstreamKey = "bank-open-account-" + IdempotencyKeys.scoped(alice.id(), key);
        ACCOUNTS.stubFor(post(urlEqualTo("/v1/accounts")).willReturn(aResponse().withStatus(503)));

        ApiResponse failed = postJson(alice, "/v1/accounts", Map.of("currency", CURRENCY), key);
        assertThat(failed.status()).isEqualTo(503);

        UUID accountId = UUID.randomUUID();
        ACCOUNTS.resetAll();
        stubOpenAccount(downstreamKey, accountId, "CUSTOMER");
        ApiResponse retried = postJson(alice, "/v1/accounts", Map.of("currency", CURRENCY), key);

        assertThat(retried.status()).isEqualTo(201);
        assertThat(retried.body().get("id").asString()).isEqualTo(accountId.toString());
    }

    @Test
    void platformRejectionIsUnprocessable() {
        User alice = onboarded("Alice", "Smith");
        ACCOUNTS.stubFor(post(urlEqualTo("/v1/accounts")).willReturn(json(400, """
                {"status":400,"detail":"currency is not supported"}
                """)));

        ApiResponse response = postJson(alice, "/v1/accounts", Map.of("currency", "XYZ"));

        assertThat(response.status()).isEqualTo(422);
        assertThat(response.body().get("detail").asString()).contains("currency is not supported");
    }
}
