package com.fintech.bank;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.fintech.bank.common.IdempotencyKeys;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class TransferRecoveryTest extends BankIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    @Autowired
    MeterRegistry meters;

    @Test
    void recoversATransferWhosePaymentOutcomeIsUnknown() {
        Parties parties = parties();
        failPaymentsWith(503);
        String key = UUID.randomUUID().toString();

        ApiResponse failed = postJson(parties.alice(), "/v1/transfers", request(parties, 700), key);

        assertThat(failed.status()).isEqualTo(503);
        StoredTransfer awaiting = storedTransfer(parties.from()).orElseThrow();
        assertThat(awaiting.paymentId()).isNull();

        UUID paymentId = UUID.randomUUID();
        stubPayment(parties.from(), paymentId, "CAPTURED", null);
        await().atMost(TIMEOUT).until(() -> paymentId.equals(storedTransfer(parties.from()).orElseThrow().paymentId()));
        stubGetPayment(paymentId, "CAPTURED", null);
        assertThat(getJson(parties.alice(), "/v1/transfers/" + awaiting.id()).body().get("status").asString())
                .isEqualTo("COMPLETED");
        assertThat(paymentKeysUsed(parties.from())).containsOnly(paymentKey(parties.alice(), key));
    }

    @Test
    void retryWithTheSameKeyCompletesTheSameTransfer() {
        Parties parties = parties();
        failPaymentsWith(503);
        String key = UUID.randomUUID().toString();
        assertThat(postJson(parties.alice(), "/v1/transfers", request(parties, 800), key).status()).isEqualTo(503);
        UUID awaitingId = storedTransfer(parties.from()).orElseThrow().id();

        stubPayment(parties.from(), UUID.randomUUID(), "CAPTURED", null);
        ApiResponse retried = postJson(parties.alice(), "/v1/transfers", request(parties, 800), key);

        assertThat(retried.status()).isEqualTo(201);
        assertThat(retried.body().get("id").asString()).isEqualTo(awaitingId.toString());
        assertThat(retried.body().get("status").asString()).isEqualTo("COMPLETED");
        assertThat(transferCount(parties.from())).isEqualTo(1);
        assertThat(paymentKeysUsed(parties.from())).containsOnly(paymentKey(parties.alice(), key));
    }

    @Test
    void rejectedPaymentLeavesNoTransfer() {
        Parties parties = parties();
        PROCESSING.stubFor(post(urlEqualTo("/v1/payments")).willReturn(json(422, """
                {"title":"Unprocessable","status":422,"detail":"Payer account is closed"}
                """)));

        ApiResponse rejected = postJson(parties.alice(), "/v1/transfers", request(parties, 900),
                UUID.randomUUID().toString());

        assertThat(rejected.status()).isEqualTo(422);
        assertThat(rejected.body().get("code").asString()).isEqualTo("REQUEST_REJECTED");
        assertThat(transferCount(parties.from())).isZero();
    }

    @Test
    void rejectsTheSameKeyForADifferentTransfer() {
        Parties parties = parties();
        failPaymentsWith(503);
        String key = UUID.randomUUID().toString();
        assertThat(postJson(parties.alice(), "/v1/transfers", request(parties, 500), key).status()).isEqualTo(503);

        ApiResponse reused = postJson(parties.alice(), "/v1/transfers", request(parties, 600), key);

        assertThat(reused.status()).isEqualTo(422);
        assertThat(reused.body().get("code").asString()).isEqualTo("IDEMPOTENCY_KEY_REUSED");
        PROCESSING.verify(0, postRequestedFor(urlEqualTo("/v1/payments"))
                .withRequestBody(matchingJsonPath("$.amount", equalTo("600"))));
        jdbc.sql("DELETE FROM transfers WHERE from_account_id = :from").param("from", parties.from()).update();
    }

    @Test
    void parksATransferThatCannotBeConfirmedAndRecoversItAfterReplay() {
        Parties parties = parties();
        failPaymentsWith(503);
        assertThat(postJson(parties.alice(), "/v1/transfers", request(parties, 1_000), UUID.randomUUID().toString())
                .status()).isEqualTo(503);
        UUID transferId = storedTransfer(parties.from()).orElseThrow().id();

        await().atMost(TIMEOUT).until(() -> storedTransfer(parties.from()).orElseThrow().parked());
        assertThat(meters.get("bank.transfers.awaiting.payment").tag("status", "needs_attention").gauge().value())
                .isGreaterThanOrEqualTo(1);

        UUID paymentId = UUID.randomUUID();
        stubPayment(parties.from(), paymentId, "CAPTURED", null);
        circuitBreakers.getAllCircuitBreakers().forEach(circuitBreaker -> circuitBreaker.reset());
        jdbc.sql("""
                        UPDATE transfers SET next_recovery_at = now(), recovery_attempts = 0
                        WHERE id = :id AND payment_id IS NULL
                        """)
                .param("id", transferId)
                .update();

        await().atMost(TIMEOUT).until(() -> paymentId.equals(storedTransfer(parties.from()).orElseThrow().paymentId()));
    }

    @Test
    void retriesARequestAbandonedInProgressOnlyAfterTheLease() {
        Parties parties = parties();
        stubPayment(parties.from(), UUID.randomUUID(), "CAPTURED", null);
        String key = UUID.randomUUID().toString();
        ApiResponse first = postJson(parties.alice(), "/v1/transfers", request(parties, 300), key);
        assertThat(first.status()).isEqualTo(201);

        abandonInProgress(parties.alice(), key, Duration.ZERO);
        assertThat(postJson(parties.alice(), "/v1/transfers", request(parties, 300), key).status()).isEqualTo(409);

        abandonInProgress(parties.alice(), key, Duration.ofHours(1));
        ApiResponse retried = postJson(parties.alice(), "/v1/transfers", request(parties, 300), key);

        assertThat(retried.status()).isEqualTo(201);
        assertThat(retried.body().get("id")).isEqualTo(first.body().get("id"));
        assertThat(transferCount(parties.from())).isEqualTo(1);
        assertThat(paymentKeysUsed(parties.from())).hasSize(1);
    }

    private Parties parties() {
        User alice = onboarded("Alice", "Smith");
        User bob = onboarded("Bob", "Brown");
        UUID from = openAccount(alice);
        openAccount(bob);
        return new Parties(alice, bob, from);
    }

    private static Map<String, Object> request(Parties parties, long amount) {
        return Map.of("fromAccountId", parties.from(), "phone", parties.bob().phone(), "amount", amount);
    }

    private void failPaymentsWith(int status) {
        PROCESSING.stubFor(post(urlEqualTo("/v1/payments")).willReturn(aResponse().withStatus(status)));
    }

    private void abandonInProgress(User user, String key, Duration claimedAgo) {
        jdbc.sql("""
                        UPDATE idempotency_keys
                        SET status = 'IN_PROGRESS', response_body = NULL, completed_at = NULL,
                            claimed_at = now() - make_interval(secs => :seconds)
                        WHERE idempotency_key = :key
                        """)
                .param("key", IdempotencyKeys.scoped(user.id(), key))
                .param("seconds", claimedAgo.toSeconds())
                .update();
    }

    private static String paymentKey(User user, String key) {
        return "bank-transfer-" + IdempotencyKeys.scoped(user.id(), key);
    }

    private List<String> paymentKeysUsed(UUID from) {
        return PROCESSING.findAll(postRequestedFor(urlEqualTo("/v1/payments"))
                        .withRequestBody(matchingJsonPath("$.payerAccountId", equalTo(from.toString()))))
                .stream()
                .map(LoggedRequest::getHeaders)
                .map(headers -> headers.getHeader("Idempotency-Key").firstValue())
                .distinct()
                .toList();
    }

    private Optional<StoredTransfer> storedTransfer(UUID from) {
        return jdbc.sql("""
                        SELECT id, payment_id, next_recovery_at IS NULL AND payment_id IS NULL AS parked
                        FROM transfers
                        WHERE from_account_id = :from
                        """)
                .param("from", from)
                .query(StoredTransfer.class)
                .optional();
    }

    private int transferCount(UUID from) {
        return jdbc.sql("SELECT count(*) FROM transfers WHERE from_account_id = :from")
                .param("from", from)
                .query(Integer.class)
                .single();
    }

    private record Parties(User alice, User bob, UUID from) {
    }

    private record StoredTransfer(UUID id, UUID paymentId, boolean parked) {
    }
}
