package com.fintech.processing;

import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.exactly;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class PaymentSagaTest extends ProcessingIntegrationTest {

    @Test
    void capturesPaymentWithinTheRequest() {
        UUID payer = UUID.randomUUID();
        UUID payee = UUID.randomUUID();
        UUID holdId = UUID.randomUUID();
        UUID transactionId = UUID.randomUUID();
        stubCreateHold(payer, holdId);
        stubCaptureHold(holdId, transactionId);

        ApiResponse response = createPayment(payer, payee, 1_000);

        assertThat(response.status()).isEqualTo(201);
        assertThat(response.body().get("status").asString()).isEqualTo("CAPTURED");
        assertThat(response.body().get("holdId").asString()).isEqualTo(holdId.toString());
        assertThat(response.body().get("ledgerTransactionId").asString()).isEqualTo(transactionId.toString());

        UUID paymentId = id(response);
        ACCOUNTS.verify(exactly(1), postRequestedFor(urlEqualTo("/v1/holds"))
                .withHeader("Idempotency-Key", equalTo("payment-" + paymentId + "-hold"))
                .withHeader("X-Actor-Id", equalTo("test"))
                .withRequestBody(matchingJsonPath("$.amount", equalTo("1000"))));
        ACCOUNTS.verify(exactly(1), postRequestedFor(urlEqualTo("/v1/holds/" + holdId + "/capture"))
                .withHeader("Idempotency-Key", equalTo("payment-" + paymentId + "-capture"))
                .withRequestBody(matchingJsonPath("$.creditAccountId", equalTo(payee.toString()))));

        List<JsonNode> events = awaitEvents("paymentId", paymentId, "PaymentCaptured");
        JsonNode captured = events.getFirst();
        assertThat(captured.get("version").asInt()).isEqualTo(1);
        assertThat(captured.get("eventId").asString()).isNotBlank();
        assertThat(captured.get("payload").get("amount").asLong()).isEqualTo(1_000);
        assertThat(captured.get("payload").get("payerAccountId").asString()).isEqualTo(payer.toString());
    }

    @Test
    void failsWithoutCompensationWhenHoldIsRejected() {
        UUID payer = UUID.randomUUID();
        ACCOUNTS.stubFor(createHoldRequest(payer).willReturn(problem(422, "Insufficient funds")));

        ApiResponse response = createPayment(payer, UUID.randomUUID(), 1_000);

        assertThat(response.body().get("status").asString()).isEqualTo("FAILED");
        assertThat(response.body().get("failureReason").asString()).isEqualTo("Insufficient funds");
        ACCOUNTS.verify(exactly(0), postRequestedFor(urlEqualTo("/v1/holds/.*")));
        awaitEvents("paymentId", id(response), "PaymentFailed");
    }

    @Test
    void releasesHoldWhenCaptureIsRejected() {
        UUID payer = UUID.randomUUID();
        UUID holdId = UUID.randomUUID();
        stubCreateHold(payer, holdId);
        ACCOUNTS.stubFor(captureHoldRequest(holdId).willReturn(problem(404, "Account not found")));
        stubReleaseHold(holdId);

        ApiResponse response = createPayment(payer, UUID.randomUUID(), 1_000);

        assertThat(response.body().get("status").asString()).isEqualTo("COMPENSATED");
        assertThat(response.body().get("failureReason").asString()).isEqualTo("Account not found");
        UUID paymentId = id(response);
        ACCOUNTS.verify(exactly(1), postRequestedFor(urlEqualTo("/v1/holds/" + holdId + "/release"))
                .withHeader("Idempotency-Key", equalTo("payment-" + paymentId + "-release")));
        awaitEvents("paymentId", paymentId, "PaymentCompensated");
    }

    @Test
    void authorizesLaterWhenAccountsServiceIsDown() {
        UUID payer = UUID.randomUUID();
        UUID holdId = UUID.randomUUID();
        stubFailingThenSucceeding(() -> createHoldRequest(payer), 5, problem(503, "Unavailable"),
                hold(201, holdId, "ACTIVE", null));
        stubCaptureHold(holdId, UUID.randomUUID());

        ApiResponse response = createPayment(payer, UUID.randomUUID(), 1_000);

        assertThat(response.status()).isEqualTo(201);
        assertThat(response.body().get("status").asString()).isEqualTo("NEW");
        UUID paymentId = id(response);
        awaitPaymentStatus(paymentId, "CAPTURED");
        ACCOUNTS.verify(exactly(6), postRequestedFor(urlEqualTo("/v1/holds"))
                .withHeader("Idempotency-Key", equalTo("payment-" + paymentId + "-hold")));
    }

    @Test
    void completesCaptureWhenAccountsServiceFailsInTheMiddle() {
        UUID payer = UUID.randomUUID();
        UUID holdId = UUID.randomUUID();
        UUID transactionId = UUID.randomUUID();
        stubCreateHold(payer, holdId);
        stubFailingThenSucceeding(() -> captureHoldRequest(holdId), 4, problem(500, "Boom"),
                hold(200, holdId, "CAPTURED", transactionId));

        ApiResponse response = createPayment(payer, UUID.randomUUID(), 1_000);

        assertThat(response.body().get("status").asString()).isEqualTo("AUTHORIZED");
        UUID paymentId = id(response);
        JsonNode payment = awaitPaymentStatus(paymentId, "CAPTURED");
        assertThat(payment.get("ledgerTransactionId").asString()).isEqualTo(transactionId.toString());
        ACCOUNTS.verify(exactly(1), postRequestedFor(urlEqualTo("/v1/holds")));
        ACCOUNTS.verify(exactly(5), postRequestedFor(urlEqualTo("/v1/holds/" + holdId + "/capture"))
                .withHeader("Idempotency-Key", equalTo("payment-" + paymentId + "-capture")));
        awaitEvents("paymentId", paymentId, "PaymentCaptured");
    }

    @Test
    void retriesCaptureAfterTimeout() {
        UUID payer = UUID.randomUUID();
        UUID holdId = UUID.randomUUID();
        stubCreateHold(payer, holdId);
        stubFailingThenSucceeding(() -> captureHoldRequest(holdId), 3,
                hold(200, holdId, "CAPTURED", UUID.randomUUID()).withFixedDelay(1_000),
                hold(200, holdId, "CAPTURED", UUID.randomUUID()));

        ApiResponse response = createPayment(payer, UUID.randomUUID(), 1_000);

        assertThat(response.body().get("status").asString()).isEqualTo("AUTHORIZED");
        awaitPaymentStatus(id(response), "CAPTURED");
    }

    @Test
    void reconcilesWithHoldStateWhenCaptureConflicts() {
        UUID payer = UUID.randomUUID();
        UUID holdId = UUID.randomUUID();
        UUID transactionId = UUID.randomUUID();
        stubCreateHold(payer, holdId);
        ACCOUNTS.stubFor(captureHoldRequest(holdId).willReturn(problem(409, "Hold is not active")));
        stubGetHold(holdId, "CAPTURED", transactionId);

        ApiResponse response = createPayment(payer, UUID.randomUUID(), 1_000);

        assertThat(response.body().get("status").asString()).isEqualTo("CAPTURED");
        assertThat(response.body().get("ledgerTransactionId").asString()).isEqualTo(transactionId.toString());
    }

    @Test
    void sameIdempotencyKeyCreatesOnePayment() {
        UUID payer = UUID.randomUUID();
        UUID payee = UUID.randomUUID();
        UUID holdId = UUID.randomUUID();
        stubCreateHold(payer, holdId);
        stubCaptureHold(holdId, UUID.randomUUID());
        String key = UUID.randomUUID().toString();

        ApiResponse first = postJson("/v1/payments", paymentRequest(payer, payee, 1_000), key);
        ApiResponse second = postJson("/v1/payments", paymentRequest(payer, payee, 1_000), key);

        assertThat(id(second)).isEqualTo(id(first));
        assertThat(second.body().get("status").asString()).isEqualTo("CAPTURED");
        ACCOUNTS.verify(exactly(1), postRequestedFor(urlEqualTo("/v1/holds")));
        assertThat(jdbc.sql("SELECT count(*) FROM payments WHERE payer_account_id = :payer")
                .param("payer", payer).query(Long.class).single()).isEqualTo(1);
    }

    @Test
    void rejectsPaymentToTheSameAccount() {
        UUID account = UUID.randomUUID();

        ApiResponse response = createPayment(account, account, 1_000);

        assertThat(response.status()).isEqualTo(422);
    }

    @Test
    void requiresIdempotencyKey() {
        ApiResponse response = postJson("/v1/payments", paymentRequest(UUID.randomUUID(), UUID.randomUUID(), 1), null);

        assertThat(response.status()).isEqualTo(400);
    }
}
