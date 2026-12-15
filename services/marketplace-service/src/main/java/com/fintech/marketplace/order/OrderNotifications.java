package com.fintech.marketplace.order;

import com.fintech.marketplace.notification.Money;
import com.fintech.marketplace.notification.NotificationRequest;
import com.fintech.marketplace.notification.NotificationRequests;
import com.fintech.marketplace.seller.SellerService;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
class OrderNotifications {

    static final String ORDER_PAID = "marketplace.order.paid";
    static final String ORDER_FAILED = "marketplace.order.failed";
    static final String ORDER_REFUNDED = "marketplace.order.refunded";
    static final String ORDER_RECEIVED = "marketplace.order.received";
    static final String ORDER_CANCELLED = "marketplace.order.cancelled";
    static final String PAYOUT_SENT = "marketplace.payout.sent";

    private final SellerService sellers;
    private final NotificationRequests notifications;

    OrderNotifications(SellerService sellers, NotificationRequests notifications) {
        this.sellers = sellers;
        this.notifications = notifications;
    }

    void paid(Order order) {
        request(order, order.buyerId(), ORDER_PAID);
        request(order, sellerOf(order), ORDER_RECEIVED);
    }

    void failed(Order order) {
        request(order, order.buyerId(), ORDER_FAILED);
    }

    void refunded(Order order) {
        request(order, order.buyerId(), ORDER_REFUNDED);
    }

    void cancelled(Order order) {
        request(order, sellerOf(order), ORDER_CANCELLED);
    }

    void paidOut(Order order) {
        request(order, sellerOf(order), PAYOUT_SENT);
    }

    private String sellerOf(Order order) {
        return sellers.get(order.sellerId()).userId();
    }

    private void request(Order order, String userId, String template) {
        notifications.request(new NotificationRequest("marketplace-order-" + order.id() + "-" + template, userId,
                template,
                Map.of("productTitle", order.productTitle(), "quantity", String.valueOf(order.quantity())),
                Map.of("amount", new Money(order.amount(), order.currency()))));
    }
}
