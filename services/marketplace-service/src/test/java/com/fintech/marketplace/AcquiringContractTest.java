package com.fintech.marketplace;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static org.assertj.core.api.Assertions.assertThat;

import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslRequestWithPath;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.V4Pact;
import au.com.dius.pact.core.model.annotations.Pact;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "acquiring-sim", pactVersion = PactSpecVersion.V4, port = AcquiringContractTest.PORT)
class AcquiringContractTest extends MarketplaceIntegrationTest {

    static final String PORT = "18185";
    private static final String STATUSES = "PROCESSING|CAPTURED|DECLINED";
    private static final UUID CARD_PAYMENT = UUID.fromString("01a28000-0000-7000-8000-000000000031");
    private static final UUID CARD_REFUND = UUID.fromString("01a28000-0000-7000-8000-000000000032");
    private static final UUID DECLINED_CARD_PAYMENT = UUID.fromString("01a28000-0000-7000-8000-000000000033");

    @Pact(consumer = "marketplace-service")
    V4Pact chargeAndRefund(PactDslWithProvider builder) {
        return charge(builder, "a request to charge a card", "tok_delayed", "1")
                .willRespondWith()
                .status(201)
                .body(new PactDslJsonBody()
                        .uuid("id", CARD_PAYMENT)
                        .stringValue("status", "PROCESSING"))
                .given("a captured card payment exists")
                .uponReceiving("a request for the state of a card payment")
                .method("GET")
                .pathFromProviderState("/v1/card-payments/${cardPaymentId}", "/v1/card-payments/" + CARD_PAYMENT)
                .matchHeader("Authorization", "Bearer .+", "Bearer service-token")
                .willRespondWith()
                .status(200)
                .body(new PactDslJsonBody()
                        .uuid("id", CARD_PAYMENT)
                        .stringMatcher("status", STATUSES, "CAPTURED"))
                .given("a captured card payment exists")
                .uponReceiving("a request to refund a card payment")
                .method("POST")
                .pathFromProviderState("/v1/card-payments/${cardPaymentId}/refunds",
                        "/v1/card-payments/" + CARD_PAYMENT + "/refunds")
                .matchHeader("Content-Type", "application/json(;.*)?", "application/json")
                .matchHeader("Authorization", "Bearer .+", "Bearer service-token")
                .matchHeader("Idempotency-Key", "marketplace-order-.+-card-refund-\\d+",
                        "marketplace-order-1-card-refund-0")
                .matchHeader("X-Actor-Id", ".+", "user-1")
                .body(new PactDslJsonBody().integerType("amount", 24_000L))
                .willRespondWith()
                .status(201)
                .body(new PactDslJsonBody()
                        .uuid("id", CARD_REFUND)
                        .stringValue("status", "COMPLETED"))
                .toPact(V4Pact.class);
    }

    @Pact(consumer = "marketplace-service")
    V4Pact declinedCharge(PactDslWithProvider builder) {
        return charge(builder, "a request to charge a card without money", "tok_insufficient_funds", "2")
                .willRespondWith()
                .status(201)
                .body(new PactDslJsonBody()
                        .uuid("id", DECLINED_CARD_PAYMENT)
                        .stringValue("status", "DECLINED")
                        .stringType("declineReason", "Insufficient funds on the card"))
                .toPact(V4Pact.class);
    }

    @Test
    @PactTestFor(pactMethod = "chargeAndRefund")
    void chargesAndRefundsACard() {
        User buyer = newUser();
        UUID productId = addProduct(openShop(), 12_000, 5);
        UUID paymentId = UUID.randomUUID();
        stubPayment(SETTLEMENT_ACCOUNT, paymentId, "CAPTURED", null);
        stubRefund(paymentId, UUID.randomUUID(), "COMPLETED", null);
        routeToPactMockServer();

        ApiResponse order = buyWith("tok_delayed", buyer, productId);
        awaitOrder(buyer, order.id(), "PAID");
        ApiResponse refund = postJson(buyer, "/v1/orders/" + order.id() + "/refund", null);

        assertThat(refund.text("status")).isEqualTo("REFUNDED");
    }

    @Test
    @PactTestFor(pactMethod = "declinedCharge")
    void reportsADeclinedCard() {
        UUID productId = addProduct(openShop(), 12_000, 5);
        routeToPactMockServer();

        ApiResponse order = buyWith("tok_insufficient_funds", newUser(), productId);

        assertThat(order.text("status")).isEqualTo("FAILED");
        assertThat(order.text("failureReason")).isEqualTo("Insufficient funds on the card");
    }

    private void routeToPactMockServer() {
        ACQUIRING.stubFor(any(anyUrl()).willReturn(aResponse().proxiedFrom("http://localhost:" + PORT)));
    }

    private ApiResponse buyWith(String cardToken, User buyer, UUID productId) {
        return postJson(buyer, "/v1/orders", Map.of("productId", productId, "quantity", 2, "cardToken", cardToken));
    }

    private static PactDslRequestWithPath charge(PactDslWithProvider builder, String description, String cardToken,
            String order) {
        return builder
                .uponReceiving(description)
                .method("POST")
                .path("/v1/card-payments")
                .matchHeader("Content-Type", "application/json(;.*)?", "application/json")
                .matchHeader("Authorization", "Bearer .+", "Bearer service-token")
                .matchHeader("Idempotency-Key", "marketplace-order-.+-charge-\\d+",
                        "marketplace-order-" + order + "-charge-0")
                .matchHeader("X-Actor-Id", ".+", "user-1")
                .body(new PactDslJsonBody()
                        .stringValue("cardToken", cardToken)
                        .integerType("amount", 24_000L)
                        .stringMatcher("currency", "[A-Z]{3}", CURRENCY)
                        .stringMatcher("merchantReference", ".{1,100}", "contract-order-" + order));
    }
}
