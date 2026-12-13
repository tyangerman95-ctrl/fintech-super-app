package com.fintech.bank;

import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TransferTest extends BankIntegrationTest {

    @Test
    void findsRecipientByPhone() {
        User alice = onboarded("Alice", "Smith");
        User bob = onboarded("Bob", "Brown");
        openAccount(bob);

        ApiResponse recipient = postJson(alice, "/v1/recipients/search", Map.of("phone", bob.phone()), null);

        assertThat(recipient.status()).isEqualTo(200);
        assertThat(recipient.body().get("displayName").asString()).isEqualTo("Bob B.");
        assertThat(postJson(alice, "/v1/recipients/search", Map.of("phone", "+70000000000"), null).status())
                .isEqualTo(404);
        assertThat(postJson(alice, "/v1/recipients/search", Map.of("phone", "12345"), null).status())
                .isEqualTo(400);
    }

    @Test
    void transfersByPhoneThroughProcessing() {
        User alice = onboarded("Alice", "Smith");
        User bob = onboarded("Bob", "Brown");
        UUID from = openAccount(alice);
        UUID to = openAccount(bob);
        UUID paymentId = UUID.randomUUID();
        stubPayment(from, paymentId, "CAPTURED", null);

        ApiResponse response = transfer(alice, from, bob.phone(), 12_000);

        assertThat(response.status()).isEqualTo(201);
        assertThat(response.body().get("status").asString()).isEqualTo("COMPLETED");
        assertThat(response.body().get("recipientName").asString()).isEqualTo("Bob B.");
        PROCESSING.verify(postRequestedFor(urlEqualTo("/v1/payments"))
                .withHeader("Authorization", equalTo("Bearer " + SERVICE_TOKEN))
                .withHeader("X-Actor-Id", equalTo(alice.id()))
                .withRequestBody(matchingJsonPath("$.payerAccountId", equalTo(from.toString())))
                .withRequestBody(matchingJsonPath("$.payeeAccountId", equalTo(to.toString())))
                .withRequestBody(matchingJsonPath("$.amount", equalTo("12000"))));

        String transferId = response.body().get("id").asString();
        stubGetPayment(paymentId, "COMPENSATED", "late reversal");
        ApiResponse current = getJson(alice, "/v1/transfers/" + transferId);
        assertThat(current.body().get("status").asString()).isEqualTo("FAILED");
        assertThat(getJson(bob, "/v1/transfers/" + transferId).status()).isEqualTo(404);
    }

    @Test
    void reportsFailedPayment() {
        User alice = onboarded("Alice", "Smith");
        User bob = onboarded("Bob", "Brown");
        UUID from = openAccount(alice);
        openAccount(bob);
        stubPayment(from, UUID.randomUUID(), "FAILED", "Insufficient funds");

        ApiResponse response = transfer(alice, from, bob.phone(), 1_000_000);

        assertThat(response.status()).isEqualTo(201);
        assertThat(response.body().get("status").asString()).isEqualTo("FAILED");
        assertThat(response.body().get("failureReason").asString()).isEqualTo("Insufficient funds");
    }

    @Test
    void repeatedRequestDoesNotPayTwice() {
        User alice = onboarded("Alice", "Smith");
        User bob = onboarded("Bob", "Brown");
        UUID from = openAccount(alice);
        openAccount(bob);
        stubPayment(from, UUID.randomUUID(), "CAPTURED", null);
        Map<String, Object> request = Map.of("fromAccountId", from, "phone", bob.phone(), "amount", 500);
        String key = UUID.randomUUID().toString();

        ApiResponse first = postJson(alice, "/v1/transfers", request, key);
        ApiResponse second = postJson(alice, "/v1/transfers", request, key);

        assertThat(second.body()).isEqualTo(first.body());
        PROCESSING.verify(1, postRequestedFor(urlEqualTo("/v1/payments")));
    }

    @Test
    void rejectsInvalidTransfers() {
        User alice = onboarded("Alice", "Smith");
        User bob = onboarded("Bob", "Brown");
        User carol = onboarded("Carol", "White");
        UUID alicesAccount = openAccount(alice);
        UUID bobsAccount = openAccount(bob);

        assertThat(transfer(alice, alicesAccount, alice.phone(), 100).status()).isEqualTo(422);
        assertThat(transfer(alice, alicesAccount, carol.phone(), 100).status()).isEqualTo(404);
        assertThat(transfer(alice, bobsAccount, carol.phone(), 100).status()).isEqualTo(404);
        assertThat(transfer(alice, alicesAccount, bob.phone(), 0).status()).isEqualTo(400);
        PROCESSING.verify(0, postRequestedFor(urlEqualTo("/v1/payments")));
    }

    private ApiResponse transfer(User sender, UUID from, String phone, long amount) {
        return postJson(sender, "/v1/transfers", Map.of("fromAccountId", from, "phone", phone, "amount", amount));
    }
}
