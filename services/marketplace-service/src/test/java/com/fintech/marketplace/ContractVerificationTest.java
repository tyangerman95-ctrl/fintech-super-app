package com.fintech.marketplace;

import au.com.dius.pact.provider.PactVerifyProvider;
import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.MessageTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import java.util.List;
import java.util.UUID;
import org.apache.hc.core5.http.HttpRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.http.HttpHeaders;
import tools.jackson.databind.JsonNode;

@Provider("marketplace-service")
@PactFolder("../../contracts")
class ContractVerificationTest extends MarketplaceIntegrationTest {

    private User buyer;
    private User seller;

    @BeforeEach
    void target(PactVerificationContext context) {
        context.setTarget(new HttpTestTarget("localhost", port));
        context.addAdditionalTarget(new MessageTestTarget(List.of(getClass().getPackageName())));
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void honoursConsumerContracts(PactVerificationContext context, HttpRequest request) {
        if (request != null) {
            request.setHeader(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token());
        }
        context.verifyInteraction();
    }

    @State("an order was paid")
    void paid() {
        Shop shop = openShop();
        seller = shop.owner();
        buyer = paidOrder(shop).buyer();
    }

    @State("an order was not paid")
    void notPaid() {
        buyer = newUser();
        UUID productId = addProduct(openShop(), 12_000, 5);
        stubCharge(UUID.randomUUID(), "DECLINED", "Insufficient funds on the card");
        buy(buyer, productId, 1);
    }

    @State("an order was refunded")
    void refunded() {
        Shop shop = openShop();
        seller = shop.owner();
        PaidOrder order = paidOrder(shop);
        buyer = order.buyer();
        stubRefund(order.paymentId(), UUID.randomUUID(), "COMPLETED", null);
        stubCardRefund(order.cardPaymentId());
        refund(order);
    }

    @State("an order was received by the buyer")
    void received() {
        Shop shop = openShop();
        seller = shop.owner();
        PaidOrder order = paidOrder(shop);
        stubPayment(shop.escrowAccount(), UUID.randomUUID(), "CAPTURED", null);
        confirmReceipt(order);
    }

    @PactVerifyProvider("an order paid notification request")
    String orderPaid() {
        return request(buyer, "marketplace.order.paid");
    }

    @PactVerifyProvider("an order received notification request")
    String orderReceived() {
        return request(seller, "marketplace.order.received");
    }

    @PactVerifyProvider("an order failed notification request")
    String orderFailed() {
        return request(buyer, "marketplace.order.failed");
    }

    @PactVerifyProvider("an order refunded notification request")
    String orderRefunded() {
        return request(buyer, "marketplace.order.refunded");
    }

    @PactVerifyProvider("an order cancelled notification request")
    String orderCancelled() {
        return request(seller, "marketplace.order.cancelled");
    }

    @PactVerifyProvider("a payout sent notification request")
    String payoutSent() {
        return request(seller, "marketplace.payout.sent");
    }

    private String request(User user, String template) {
        return notificationRequests(user).stream()
                .filter(envelope -> template.equals(envelope.get("payload").get("template").asString()))
                .map(JsonNode::toString)
                .findFirst()
                .orElseThrow();
    }
}
