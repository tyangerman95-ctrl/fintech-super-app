package com.fintech.processing;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.exactly;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class RefundTest extends ProcessingIntegrationTest {

    @Test
    void refundsCapturedPaymentWithReversingTransaction() {
        UUID payer = UUID.randomUUID();
        UUID payee = UUID.randomUUID();
        UUID paymentId = capturedPayment(payer, payee, 1_000);
        UUID transactionId = UUID.randomUUID();
        stubLedgerTransaction(payee, transactionId);

        ApiResponse response = refund(paymentId, 1_000);

        assertThat(response.status()).isEqualTo(201);
        assertThat(response.body().get("status").asString()).isEqualTo("COMPLETED");
        assertThat(response.body().get("ledgerTransactionId").asString()).isEqualTo(transactionId.toString());
        UUID refundId = id(response);
        ACCOUNTS.verify(exactly(1), postRequestedFor(urlEqualTo("/v1/ledger-transactions"))
                .withHeader("Idempotency-Key", equalTo("refund-" + refundId))
                .withRequestBody(matchingJsonPath("$.debitAccountId", equalTo(payee.toString())))
                .withRequestBody(matchingJsonPath("$.creditAccountId", equalTo(payer.toString())))
                .withRequestBody(matchingJsonPath("$.amount", equalTo("1000"))));
        assertThat(payment(paymentId).get("refundedAmount").asLong()).isEqualTo(1_000);
        assertThat(payment(paymentId).get("status").asString()).isEqualTo("CAPTURED");
        awaitEvents("refundId", refundId, "PaymentRefunded");
    }

    @Test
    void refundsCannotExceedThePayment() {
        UUID payee = UUID.randomUUID();
        UUID paymentId = capturedPayment(UUID.randomUUID(), payee, 1_000);
        stubLedgerTransaction(payee, UUID.randomUUID());

        assertThat(refund(paymentId, 600).status()).isEqualTo(201);
        assertThat(refund(paymentId, 500).status()).isEqualTo(422);
        assertThat(refund(paymentId, 400).status()).isEqualTo(201);
        assertThat(payment(paymentId).get("refundedAmount").asLong()).isEqualTo(1_000);
    }

    @Test
    void parallelRefundsNeverExceedThePayment() throws Exception {
        UUID payee = UUID.randomUUID();
        UUID paymentId = capturedPayment(UUID.randomUUID(), payee, 1_000);
        stubLedgerTransaction(payee, UUID.randomUUID());

        List<Callable<Integer>> tasks = Collections.nCopies(10, () -> refund(paymentId, 200).status());
        List<Integer> statuses = runInParallel(tasks);

        assertThat(statuses).filteredOn(status -> status == 201).hasSize(5);
        assertThat(statuses).filteredOn(status -> status == 422).hasSize(5);
        assertThat(payment(paymentId).get("refundedAmount").asLong()).isEqualTo(1_000);
    }

    @Test
    void rejectsRefundOfPaymentThatWasNotCaptured() {
        UUID payer = UUID.randomUUID();
        ACCOUNTS.stubFor(createHoldRequest(payer).willReturn(problem(422, "Insufficient funds")));
        UUID paymentId = id(createPayment(payer, UUID.randomUUID(), 1_000));

        assertThat(refund(paymentId, 100).status()).isEqualTo(409);
        assertThat(refund(UUID.randomUUID(), 100).status()).isEqualTo(404);
    }

    @Test
    void failedRefundReturnsTheRefundableAmount() {
        UUID payee = UUID.randomUUID();
        UUID paymentId = capturedPayment(UUID.randomUUID(), payee, 1_000);
        ACCOUNTS.stubFor(ledgerTransactionRequest(payee).willReturn(problem(422, "Insufficient funds")));

        ApiResponse response = refund(paymentId, 1_000);

        assertThat(response.body().get("status").asString()).isEqualTo("FAILED");
        assertThat(response.body().get("failureReason").asString()).isEqualTo("Insufficient funds");
        assertThat(payment(paymentId).get("refundedAmount").asLong()).isZero();
        awaitEvents("refundId", id(response), "RefundFailed");
    }

    @Test
    void completesRefundWhenAccountsServiceComesBack() {
        UUID payee = UUID.randomUUID();
        UUID paymentId = capturedPayment(UUID.randomUUID(), payee, 1_000);
        UUID transactionId = UUID.randomUUID();
        stubFailingThenSucceeding(() -> ledgerTransactionRequest(payee), 4, problem(503, "Unavailable"),
                aResponse()
                        .withStatus(201)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"id\":\"" + transactionId + "\"}"));

        ApiResponse response = refund(paymentId, 300);

        assertThat(response.body().get("status").asString()).isEqualTo("NEW");
        JsonNode refund = awaitRefundStatus(id(response), "COMPLETED");
        assertThat(refund.get("ledgerTransactionId").asString()).isEqualTo(transactionId.toString());
    }

    private ApiResponse refund(UUID paymentId, long amount) {
        return postJson("/v1/payments/" + paymentId + "/refunds", Map.of("amount", amount));
    }
}
