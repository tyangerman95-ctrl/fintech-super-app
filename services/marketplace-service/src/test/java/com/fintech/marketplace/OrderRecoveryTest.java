package com.fintech.marketplace;

import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.moreThanOrExactly;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.github.tomakehurst.wiremock.stubbing.Scenario;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class OrderRecoveryTest extends MarketplaceIntegrationTest {

    @Test
    void chargeWithALateAnswerIsRepeatedWithTheSameKey() {
        User buyer = newUser();
        UUID productId = addProduct(openShop(), 12_000, 5);
        UUID cardPaymentId = UUID.randomUUID();
        ACQUIRING.stubFor(chargeRequest().inScenario("late").whenScenarioStateIs(Scenario.STARTED)
                .willReturn(cardPayment(201, cardPaymentId, "CAPTURED", null).withFixedDelay(1_500))
                .willSetStateTo("charged"));
        ACQUIRING.stubFor(chargeRequest().inScenario("late").whenScenarioStateIs("charged")
                .willReturn(cardPayment(201, cardPaymentId, "CAPTURED", null)));
        stubPayment(SETTLEMENT_ACCOUNT, UUID.randomUUID(), "CAPTURED", null);

        ApiResponse response = buy(buyer, productId, 1);

        awaitOrder(buyer, response.id(), "PAID");
        ACQUIRING.verify(2, postRequestedFor(urlEqualTo("/v1/card-payments"))
                .withHeader("Idempotency-Key", equalTo("marketplace-order-" + response.id() + "-charge-0")));
    }

    @Test
    void delayedChargeIsPolledUntilItSettles() {
        User buyer = newUser();
        UUID productId = addProduct(openShop(), 12_000, 5);
        UUID cardPaymentId = UUID.randomUUID();
        stubCharge(cardPaymentId, "PROCESSING", null);
        stubGetCardPayment(cardPaymentId, "PROCESSING");
        stubPayment(SETTLEMENT_ACCOUNT, UUID.randomUUID(), "CAPTURED", null);

        ApiResponse response = buy(buyer, productId, 1);
        assertThat(response.text("status")).isEqualTo("PROCESSING");

        stubGetCardPayment(cardPaymentId, "CAPTURED");
        awaitOrder(buyer, response.id(), "PAID");
        ACQUIRING.verify(1, postRequestedFor(urlEqualTo("/v1/card-payments")));
    }

    @Test
    void orderContinuesWhenProcessingComesBack() {
        User buyer = newUser();
        UUID productId = addProduct(openShop(), 12_000, 5);
        stubCharge(UUID.randomUUID(), "CAPTURED", null);
        PROCESSING.stubFor(paymentFrom(SETTLEMENT_ACCOUNT).willReturn(problem(503, "Unavailable")));

        ApiResponse response = buy(buyer, productId, 1);
        assertThat(response.status()).isEqualTo(201);
        assertThat(response.text("status")).isEqualTo("PROCESSING");

        stubPayment(SETTLEMENT_ACCOUNT, UUID.randomUUID(), "CAPTURED", null);
        circuitBreakers.circuitBreaker("processing").reset();
        awaitOrder(buyer, response.id(), "PAID");
        ACQUIRING.verify(1, postRequestedFor(urlEqualTo("/v1/card-payments")));
        assertThat(notifiedTemplates(buyer)).containsExactly("marketplace.order.paid");
    }

    @Test
    void paymentInProgressIsPolledUntilItFinishes() {
        User buyer = newUser();
        UUID productId = addProduct(openShop(), 12_000, 5);
        UUID paymentId = UUID.randomUUID();
        stubCharge(UUID.randomUUID(), "CAPTURED", null);
        stubPayment(SETTLEMENT_ACCOUNT, paymentId, "AUTHORIZED", null);
        PROCESSING.stubFor(get(urlEqualTo("/v1/payments/" + paymentId))
                .willReturn(payment(200, paymentId, "CAPTURED", null)));

        ApiResponse response = buy(buyer, productId, 1);

        awaitOrder(buyer, response.id(), "PAID");
        PROCESSING.verify(1, postRequestedFor(urlEqualTo("/v1/payments")));
    }

    @Test
    void orderAbandonedByADeadInstanceIsTakenOver() {
        PaidOrder order = paidOrder(openShop());
        UUID abandoned = order.id();
        jdbc.sql("""
                        UPDATE orders
                        SET status = 'RECORDING_PAYMENT', payment_id = NULL, next_attempt_at = now()
                        WHERE id = :id
                        """)
                .param("id", abandoned)
                .update();

        awaitOrder(order.buyer(), abandoned, "PAID");
        assertThat(notifiedTemplates(order.buyer())).containsOnly("marketplace.order.paid");
        PROCESSING.verify(2, postRequestedFor(urlEqualTo("/v1/payments"))
                .withHeader("Idempotency-Key", equalTo("marketplace-order-" + abandoned + "-payment-0")));
    }

    @Test
    void orderIsParkedAfterTheLastAttemptAndCanBeReplayed() {
        User buyer = newUser();
        UUID productId = addProduct(openShop(), 12_000, 5);
        ACQUIRING.stubFor(chargeRequest().willReturn(problem(503, "Unavailable")));

        ApiResponse response = buy(buyer, productId, 1);
        await().atMost(TIMEOUT).until(() -> needsAttention(response.id()));

        assertThat(order(buyer, response.id()).get("status").asString()).isEqualTo("PROCESSING");
        assertThat(stock(productId)).isEqualTo(4);
        assertThat(parkedOrders()).isPositive();

        stubCharge(UUID.randomUUID(), "CAPTURED", null);
        stubPayment(SETTLEMENT_ACCOUNT, UUID.randomUUID(), "CAPTURED", null);
        circuitBreakers.circuitBreaker("acquiring").reset();
        jdbc.sql("UPDATE orders SET attempts = 0, next_attempt_at = now() WHERE id = :id")
                .param("id", response.id())
                .update();
        awaitOrder(buyer, response.id(), "PAID");
    }

    @Test
    void refusedPayoutNeedsAttentionAndIsReplayedWithANewKey() {
        Shop shop = openShop();
        PaidOrder order = paidOrder(shop);
        stubPayment(shop.escrowAccount(), UUID.randomUUID(), "FAILED", "Account not found");

        assertThat(confirmReceipt(order).text("status")).isEqualTo("PAYING_OUT");
        assertThat(needsAttention(order.id())).isTrue();

        stubPayment(shop.escrowAccount(), UUID.randomUUID(), "CAPTURED", null);
        jdbc.sql("""
                        UPDATE orders
                        SET key_revision = key_revision + 1, payout_id = NULL, attempts = 0, next_attempt_at = now()
                        WHERE id = :id
                        """)
                .param("id", order.id())
                .update();

        awaitOrder(order.buyer(), order.id(), "COMPLETED");
        PROCESSING.verify(1, postRequestedFor(urlEqualTo("/v1/payments"))
                .withHeader("Idempotency-Key", equalTo("marketplace-order-" + order.id() + "-payout-1")));
    }

    @Test
    void refundKeepsTryingToReachTheCard() {
        PaidOrder order = paidOrder(openShop());
        stubRefund(order.paymentId(), UUID.randomUUID(), "COMPLETED", null);
        ACQUIRING.stubFor(post(urlEqualTo("/v1/card-payments/" + order.cardPaymentId() + "/refunds"))
                .willReturn(problem(503, "Unavailable")));

        assertThat(refund(order).text("status")).isEqualTo("REFUNDING");

        stubCardRefund(order.cardPaymentId());
        jdbc.sql("UPDATE orders SET attempts = 0, next_attempt_at = now() WHERE id = :id AND status = 'REFUNDING_CARD'")
                .param("id", order.id())
                .update();
        awaitOrder(order.buyer(), order.id(), "REFUNDED");
        PROCESSING.verify(1, postRequestedFor(urlEqualTo("/v1/payments/" + order.paymentId() + "/refunds")));
        ACQUIRING.verify(moreThanOrExactly(2),
                postRequestedFor(urlEqualTo("/v1/card-payments/" + order.cardPaymentId() + "/refunds"))
                        .withHeader("Idempotency-Key",
                                equalTo("marketplace-order-" + order.id() + "-card-refund-0"))
                        .withRequestBody(matchingJsonPath("$.amount", equalTo("24000"))));
    }

    private void stubGetCardPayment(UUID id, String status) {
        ACQUIRING.stubFor(get(urlEqualTo("/v1/card-payments/" + id)).willReturn(cardPayment(200, id, status, null)));
    }

    private double parkedOrders() {
        String metrics = RestClient.create("http://localhost:" + port)
                .get().uri("/actuator/prometheus").retrieve().body(String.class);
        return metrics.lines()
                .filter(line -> line.startsWith("marketplace_orders_in_progress")
                        && line.contains("status=\"needs_attention\""))
                .mapToDouble(line -> Double.parseDouble(line.substring(line.lastIndexOf(' ') + 1)))
                .sum();
    }
}
