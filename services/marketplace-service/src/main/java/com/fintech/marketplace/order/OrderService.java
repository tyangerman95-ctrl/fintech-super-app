package com.fintech.marketplace.order;

import com.fintech.marketplace.common.Audit;
import com.fintech.marketplace.common.Ids;
import com.fintech.marketplace.common.Timestamps;
import com.fintech.marketplace.product.Product;
import com.fintech.marketplace.product.ProductService;
import com.fintech.marketplace.seller.SellerService;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class OrderService {

    private final OrderRepository orders;
    private final OrderTransitions transitions;
    private final ProductService products;
    private final SellerService sellers;
    private final OrderSagaProperties saga;

    OrderService(OrderRepository orders, OrderTransitions transitions, ProductService products,
            SellerService sellers, OrderSagaProperties saga) {
        this.orders = orders;
        this.transitions = transitions;
        this.products = products;
        this.sellers = sellers;
        this.saga = saga;
    }

    @Transactional
    public OrderResponse place(String buyerId, CreateOrderRequest request, Audit audit) {
        Product product = products.get(request.productId());
        if (sellers.get(product.sellerId()).userId().equals(buyerId)) {
            throw new OwnProductException();
        }
        products.reserve(product.id(), request.quantity());

        Instant now = Timestamps.now();
        Order order = new Order(Ids.newId(), buyerId, product.sellerId(), product.id(), product.title(),
                request.quantity(), Math.multiplyExact(product.price(), request.quantity()), product.currency(),
                request.cardToken(), OrderStatus.CHARGING_CARD, null, null, null, null, null, 0, 0, now);
        orders.insert(order, now.plus(saga.lease()), audit);
        return OrderResponse.from(order);
    }

    @Transactional
    public OrderResponse confirmReceipt(String buyerId, UUID id) {
        Order order = require(buyerId, id);
        if (!transitions.receiptConfirmed(order)) {
            throw new OrderNotPaidException(order);
        }
        return OrderResponse.from(order);
    }

    @Transactional
    public OrderResponse refund(String buyerId, UUID id) {
        Order order = require(buyerId, id);
        if (!transitions.refundRequested(order)) {
            throw new OrderNotPaidException(order);
        }
        return OrderResponse.from(order);
    }

    OrderResponse get(String buyerId, UUID id) {
        return OrderResponse.from(require(buyerId, id));
    }

    OrderPage pageOfBuyer(String buyerId, UUID before, int limit) {
        return OrderPage.of(orders.pageOfBuyer(buyerId, before, limit), limit);
    }

    OrderPage pageOfSeller(String userId, UUID before, int limit) {
        return OrderPage.of(orders.pageOfSeller(sellers.requireByUser(userId).id(), before, limit), limit);
    }

    private Order require(String buyerId, UUID id) {
        return orders.findOfBuyer(buyerId, id).orElseThrow(() -> new OrderNotFoundException(id));
    }
}
