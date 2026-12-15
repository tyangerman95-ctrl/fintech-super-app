package com.fintech.marketplace;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static org.assertj.core.api.Assertions.assertThat;

import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.V4Pact;
import au.com.dius.pact.core.model.annotations.Pact;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "processing-service", pactVersion = PactSpecVersion.V4,
        port = ProcessingContractTest.PORT)
class ProcessingContractTest extends MarketplaceIntegrationTest {

    static final String PORT = "18184";
    private static final String PAYMENT_STATUSES = "NEW|AUTHORIZED|CAPTURED|FAILED|COMPENSATING|COMPENSATED";
    private static final String REFUND_STATUSES = "NEW|COMPLETED|FAILED";
    private static final UUID PAYMENT = UUID.fromString("01a28000-0000-7000-8000-000000000021");
    private static final UUID REFUND = UUID.fromString("01a28000-0000-7000-8000-000000000022");

    @Pact(consumer = "marketplace-service")
    V4Pact payAndRefund(PactDslWithProvider builder) {
        return builder
                .given("the payer has enough funds")
                .uponReceiving("a request to move an order payment to escrow")
                .method("POST")
                .path("/v1/payments")
                .matchHeader("Content-Type", "application/json(;.*)?", "application/json")
                .matchHeader("Authorization", "Bearer .+", "Bearer service-token")
                .matchHeader("Idempotency-Key", "marketplace-order-.+-payment-\\d+", "marketplace-order-1-payment-0")
                .matchHeader("X-Actor-Id", ".+", "user-1")
                .body(new PactDslJsonBody()
                        .uuid("payerAccountId")
                        .uuid("payeeAccountId")
                        .integerType("amount", 1_000L)
                        .stringMatcher("currency", "[A-Z]{3}", CURRENCY))
                .willRespondWith()
                .status(201)
                .body(state(PAYMENT, PAYMENT_STATUSES, "AUTHORIZED"))
                .given("a payment exists")
                .uponReceiving("a request for the state of an order payment")
                .method("GET")
                .pathFromProviderState("/v1/payments/${paymentId}", "/v1/payments/" + PAYMENT)
                .matchHeader("Authorization", "Bearer .+", "Bearer service-token")
                .willRespondWith()
                .status(200)
                .body(state(PAYMENT, PAYMENT_STATUSES, "CAPTURED"))
                .given("a payment exists")
                .uponReceiving("a request to refund an order payment")
                .method("POST")
                .pathFromProviderState("/v1/payments/${paymentId}/refunds", "/v1/payments/" + PAYMENT + "/refunds")
                .matchHeader("Content-Type", "application/json(;.*)?", "application/json")
                .matchHeader("Authorization", "Bearer .+", "Bearer service-token")
                .matchHeader("Idempotency-Key", "marketplace-order-.+-refund-\\d+", "marketplace-order-1-refund-0")
                .matchHeader("X-Actor-Id", ".+", "user-1")
                .body(new PactDslJsonBody().integerType("amount", 1_000L))
                .willRespondWith()
                .status(201)
                .body(state(REFUND, REFUND_STATUSES, "NEW"))
                .given("a refund exists")
                .uponReceiving("a request for the state of a refund")
                .method("GET")
                .pathFromProviderState("/v1/refunds/${refundId}", "/v1/refunds/" + REFUND)
                .matchHeader("Authorization", "Bearer .+", "Bearer service-token")
                .willRespondWith()
                .status(200)
                .body(state(REFUND, REFUND_STATUSES, "COMPLETED"))
                .toPact(V4Pact.class);
    }

    @Test
    @PactTestFor(pactMethod = "payAndRefund")
    void paysAndRefundsAnOrder() {
        User buyer = newUser();
        UUID productId = addProduct(openShop(), 500, 5);
        UUID cardPaymentId = UUID.randomUUID();
        stubCharge(cardPaymentId, "CAPTURED", null);
        stubCardRefund(cardPaymentId);
        PROCESSING.stubFor(any(anyUrl()).willReturn(aResponse().proxiedFrom("http://localhost:" + PORT)));

        ApiResponse order = buy(buyer, productId, 2);
        awaitOrder(buyer, order.id(), "PAID");
        ApiResponse refund = postJson(buyer, "/v1/orders/" + order.id() + "/refund", null);

        assertThat(refund.status()).isEqualTo(200);
        awaitOrder(buyer, order.id(), "REFUNDED");
    }

    private static PactDslJsonBody state(UUID id, String statuses, String example) {
        return new PactDslJsonBody()
                .uuid("id", id)
                .stringMatcher("status", statuses, example);
    }
}
