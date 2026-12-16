package com.fintech.marketplace;

import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

class OrderTest extends MarketplaceIntegrationTest {

    @Test
    void purchaseChargesTheCardAndMovesMoneyToTheSellersEscrowAccount() {
        Shop shop = openShop();

        PaidOrder order = paidOrder(shop);

        ACQUIRING.verify(1, postRequestedFor(urlEqualTo("/v1/card-payments"))
                .withHeader("Idempotency-Key", equalTo("marketplace-order-" + order.id() + "-charge-0"))
                .withHeader("X-Actor-Id", equalTo(order.buyer().id()))
                .withHeader("Authorization", equalTo("Bearer token-for-platforms"))
                .withRequestBody(matchingJsonPath("$.amount", equalTo("24000")))
                .withRequestBody(matchingJsonPath("$.merchantReference", equalTo(order.id().toString()))));
        PROCESSING.verify(1, postRequestedFor(urlEqualTo("/v1/payments"))
                .withHeader("Idempotency-Key", equalTo("marketplace-order-" + order.id() + "-payment-0"))
                .withRequestBody(matchingJsonPath("$.payerAccountId", equalTo(SETTLEMENT_ACCOUNT.toString())))
                .withRequestBody(matchingJsonPath("$.payeeAccountId", equalTo(shop.escrowAccount().toString())))
                .withRequestBody(matchingJsonPath("$.amount", equalTo("24000"))));
        assertThat(stock(order.productId())).isEqualTo(3);
        assertThat(notifiedTemplates(order.buyer())).containsExactly("marketplace.order.paid");
        assertThat(notifiedTemplates(shop.owner())).containsExactly("marketplace.order.received");
    }

    @Test
    void declinedCardFailsTheOrderAndReturnsStock() {
        User buyer = newUser();
        UUID productId = addProduct(openShop(), 12_000, 5);
        stubCharge(UUID.randomUUID(), "DECLINED", "Insufficient funds on the card");

        ApiResponse response = buy(buyer, productId, 2);

        assertThat(response.status()).isEqualTo(201);
        assertThat(response.text("status")).isEqualTo("FAILED");
        assertThat(response.text("failureReason")).isEqualTo("Insufficient funds on the card");
        assertThat(stock(productId)).isEqualTo(5);
        assertThat(notifiedTemplates(buyer)).containsExactly("marketplace.order.failed");
        PROCESSING.verify(0, postRequestedFor(anyUrl()));
    }

    @Test
    void unknownCardTokenFailsTheOrder() {
        User buyer = newUser();
        UUID productId = addProduct(openShop(), 12_000, 5);
        ACQUIRING.stubFor(chargeRequest().willReturn(problem(422, "Unknown card token")));

        ApiResponse response = buy(buyer, productId, 1);

        assertThat(response.text("status")).isEqualTo("FAILED");
        assertThat(stock(productId)).isEqualTo(5);
    }

    @Test
    void refusedLedgerPaymentReturnsTheMoneyToTheCard() {
        User buyer = newUser();
        UUID productId = addProduct(openShop(), 12_000, 5);
        UUID cardPaymentId = UUID.randomUUID();
        stubCharge(cardPaymentId, "CAPTURED", null);
        stubPayment(SETTLEMENT_ACCOUNT, UUID.randomUUID(), "COMPENSATED", "Account not found");
        stubCardRefund(cardPaymentId);

        ApiResponse response = buy(buyer, productId, 2);

        assertThat(response.text("status")).isEqualTo("FAILED");
        assertThat(stock(productId)).isEqualTo(5);
        assertThat(notifiedTemplates(buyer)).containsExactly("marketplace.order.failed");
        ACQUIRING.verify(1, postRequestedFor(urlEqualTo("/v1/card-payments/" + cardPaymentId + "/refunds"))
                .withRequestBody(matchingJsonPath("$.amount", equalTo("24000"))));
    }

    @Test
    void refundReturnsMoneyFromEscrowAndThenToTheCard() {
        Shop shop = openShop();
        PaidOrder order = paidOrder(shop);
        stubRefund(order.paymentId(), UUID.randomUUID(), "COMPLETED", null);
        stubCardRefund(order.cardPaymentId());

        ApiResponse response = refund(order);

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.text("status")).isEqualTo("REFUNDED");
        assertThat(stock(order.productId())).isEqualTo(5);
        assertThat(notifiedTemplates(order.buyer()))
                .containsExactly("marketplace.order.paid", "marketplace.order.refunded");
        assertThat(notifiedTemplates(shop.owner()))
                .containsExactly("marketplace.order.received", "marketplace.order.cancelled");
        assertThat(confirmReceipt(order).status()).isEqualTo(409);
        assertThat(refund(order).status()).isEqualTo(409);
        PROCESSING.verify(1, postRequestedFor(urlEqualTo("/v1/payments/" + order.paymentId() + "/refunds")));
        ACQUIRING.verify(1, postRequestedFor(urlEqualTo("/v1/card-payments/" + order.cardPaymentId() + "/refunds")));
    }

    @Test
    void confirmedReceiptPaysTheSeller() {
        Shop shop = openShop();
        PaidOrder order = paidOrder(shop);
        stubPayment(shop.escrowAccount(), UUID.randomUUID(), "CAPTURED", null);

        ApiResponse response = confirmReceipt(order);

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.text("status")).isEqualTo("COMPLETED");
        assertThat(notifiedTemplates(shop.owner()))
                .containsExactly("marketplace.order.received", "marketplace.payout.sent");
        assertThat(refund(order).status()).isEqualTo(409);
        PROCESSING.verify(1, postRequestedFor(urlEqualTo("/v1/payments"))
                .withHeader("Idempotency-Key", equalTo("marketplace-order-" + order.id() + "-payout-0"))
                .withRequestBody(matchingJsonPath("$.payerAccountId", equalTo(shop.escrowAccount().toString())))
                .withRequestBody(matchingJsonPath("$.payeeAccountId", equalTo(shop.payoutAccount().toString())))
                .withRequestBody(matchingJsonPath("$.amount", equalTo("24000"))));
    }

    @Test
    void parallelRefundAndReceiptNeverBothSucceed() throws Exception {
        Shop shop = openShop();
        PaidOrder order = paidOrder(shop);
        stubRefund(order.paymentId(), UUID.randomUUID(), "COMPLETED", null);
        stubCardRefund(order.cardPaymentId());
        stubPayment(shop.escrowAccount(), UUID.randomUUID(), "CAPTURED", null);
        List<Callable<Integer>> actions = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            actions.add(() -> refund(order).status());
            actions.add(() -> confirmReceipt(order).status());
        }

        List<Integer> statuses = runInParallel(actions);

        assertThat(statuses).filteredOn(status -> status == 200).hasSize(1);
        assertThat(statuses).filteredOn(status -> status == 409).hasSize(19);
        assertThat(order(order.buyer(), order.id()).get("status").asString()).isIn("REFUNDED", "COMPLETED");
    }

    @Test
    void repeatedPurchaseWithTheSameKeyIsOneOrder() {
        User buyer = newUser();
        UUID productId = addProduct(openShop(), 12_000, 5);
        stubCharge(UUID.randomUUID(), "CAPTURED", null);
        stubPayment(SETTLEMENT_ACCOUNT, UUID.randomUUID(), "CAPTURED", null);
        String key = UUID.randomUUID().toString();

        ApiResponse first = buy(buyer, productId, 1, key);
        ApiResponse second = buy(buyer, productId, 1, key);

        assertThat(second.id()).isEqualTo(first.id());
        assertThat(second.text("status")).isEqualTo("PAID");
        assertThat(stock(productId)).isEqualTo(4);
        assertThat(buy(buyer, productId, 2, key).status()).isEqualTo(422);
        ACQUIRING.verify(1, postRequestedFor(urlEqualTo("/v1/card-payments")));
    }

    @Test
    void stockIsNeverOversold() throws Exception {
        UUID productId = addProduct(openShop(), 12_000, 3);
        ACQUIRING.stubFor(chargeRequest().willReturn(problem(503, "Unavailable")));
        List<Callable<Integer>> purchases = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            purchases.add(() -> buy(newUser(), productId, 1).status());
        }

        List<Integer> statuses = runInParallel(purchases);

        assertThat(statuses).filteredOn(status -> status == 201).hasSize(3);
        assertThat(statuses).filteredOn(status -> status == 409).hasSize(7);
        assertThat(stock(productId)).isZero();
    }

    @Test
    void buyersSeeOnlyTheirOwnOrders() {
        Shop shop = openShop();
        PaidOrder order = paidOrder(shop);
        User stranger = newUser();

        assertThat(getJson(stranger, "/v1/orders/" + order.id()).status()).isEqualTo(404);
        assertThat(postJson(stranger, "/v1/orders/" + order.id() + "/refund", null).status()).isEqualTo(404);
        assertThat(postJson(stranger, "/v1/orders/" + order.id() + "/confirm-receipt", null).status())
                .isEqualTo(404);
        assertThat(getJson(stranger, "/v1/orders").body().get("orders")).isEmpty();
        assertThat(getJson(stranger, "/v1/sellers/me/orders").status()).isEqualTo(403);
        assertThat(getJson(order.buyer(), "/v1/orders").body().get("orders").get(0).get("id").asString())
                .isEqualTo(order.id().toString());
        assertThat(getJson(shop.owner(), "/v1/sellers/me/orders").body().get("orders").get(0).get("id").asString())
                .isEqualTo(order.id().toString());
    }

    @Test
    void rejectsInvalidPurchases() {
        Shop shop = openShop();
        UUID productId = addProduct(shop, 12_000, 5);

        assertThat(buy(shop.owner(), productId, 1).status()).isEqualTo(422);
        assertThat(buy(newUser(), UUID.randomUUID(), 1).status()).isEqualTo(404);
        assertThat(buy(newUser(), productId, 0).status()).isEqualTo(400);
        ApiResponse outOfStock = buy(newUser(), productId, 6);
        assertThat(outOfStock.status()).isEqualTo(409);
        assertThat(outOfStock.text("code")).isEqualTo("OUT_OF_STOCK");
        assertThat(stock(productId)).isEqualTo(5);
        ACQUIRING.verify(0, postRequestedFor(anyUrl()));
    }

    private static <T> List<T> runInParallel(List<Callable<T>> tasks) throws Exception {
        List<T> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(20)) {
            for (Future<T> future : pool.invokeAll(tasks)) {
                results.add(future.get());
            }
        }
        return results;
    }
}
