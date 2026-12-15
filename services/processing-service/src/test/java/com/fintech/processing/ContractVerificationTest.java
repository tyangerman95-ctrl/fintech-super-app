package com.fintech.processing;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;

import au.com.dius.pact.provider.PactVerifyProvider;
import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.MessageTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.hc.core5.http.HttpRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.http.HttpHeaders;

@Provider("processing-service")
@PactFolder("../../contracts")
class ContractVerificationTest extends ProcessingIntegrationTest {

    private UUID paymentId;

    @BeforeEach
    void target(PactVerificationContext context) {
        context.setTarget(new HttpTestTarget("localhost", port));
        context.addAdditionalTarget(new MessageTestTarget(List.of(getClass().getPackageName())));
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void honoursConsumerContracts(PactVerificationContext context, HttpRequest request) {
        if (request != null) {
            request.setHeader(HttpHeaders.AUTHORIZATION, "Bearer " + SERVICE_TOKEN);
        }
        context.verifyInteraction();
    }

    @State("the payer has enough funds")
    void payerHasEnoughFunds() {
        UUID holdId = UUID.randomUUID();
        ACCOUNTS.stubFor(post(urlEqualTo("/v1/holds")).willReturn(hold(201, holdId, "ACTIVE", null)));
        ACCOUNTS.stubFor(post(urlMatching("/v1/holds/.+/capture"))
                .willReturn(hold(200, holdId, "CAPTURED", UUID.randomUUID())));
    }

    @State("the payer has insufficient funds")
    void payerHasInsufficientFunds() {
        ACCOUNTS.stubFor(post(urlEqualTo("/v1/holds")).willReturn(aResponse()
                .withStatus(422)
                .withHeader("Content-Type", "application/problem+json")
                .withBody("{\"status\":422,\"detail\":\"Insufficient funds\"}")));
    }

    @State("a payment exists")
    Map<String, Object> paymentExists() {
        return Map.of("paymentId", refundablePayment().toString());
    }

    @State("a refund exists")
    Map<String, Object> refundExists() {
        ApiResponse refund = postJson("/v1/payments/" + refundablePayment() + "/refunds", Map.of("amount", 1_000));
        return Map.of("refundId", id(refund).toString());
    }

    @State("a payment was captured")
    void paymentCaptured() {
        paymentId = capturedPayment(UUID.randomUUID(), UUID.randomUUID(), 1_000);
    }

    @State("a payment failed")
    void paymentFailed() {
        payerHasInsufficientFunds();
        paymentId = id(createPayment(UUID.randomUUID(), UUID.randomUUID(), 1_000));
        awaitPaymentStatus(paymentId, "FAILED");
    }

    @PactVerifyProvider("a payment captured event")
    String paymentCapturedEvent() {
        return event("PaymentCaptured");
    }

    @PactVerifyProvider("a payment failed event")
    String paymentFailedEvent() {
        return event("PaymentFailed");
    }

    private UUID refundablePayment() {
        UUID payee = UUID.randomUUID();
        stubLedgerTransaction(payee, UUID.randomUUID());
        return capturedPayment(UUID.randomUUID(), payee, 1_000);
    }

    private String event(String type) {
        return jdbc.sql("""
                        SELECT message FROM outbox
                        WHERE event_type = :type AND CAST(message AS jsonb) -> 'payload' ->> 'paymentId' = :paymentId
                        ORDER BY position DESC
                        LIMIT 1
                        """)
                .param("type", type)
                .param("paymentId", paymentId.toString())
                .query(String.class)
                .single();
    }
}
