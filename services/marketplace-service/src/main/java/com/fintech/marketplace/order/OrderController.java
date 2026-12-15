package com.fintech.marketplace.order;

import com.fintech.idempotency.IdempotentExecutor;
import com.fintech.marketplace.common.Audit;
import com.fintech.marketplace.common.IdempotencyKeys;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class OrderController {

    private final OrderService orders;
    private final OrderSaga saga;
    private final IdempotentExecutor idempotent;

    OrderController(OrderService orders, OrderSaga saga, IdempotentExecutor idempotent) {
        this.orders = orders;
        this.saga = saga;
        this.idempotent = idempotent;
    }

    @PostMapping("/v1/orders")
    @ResponseStatus(HttpStatus.CREATED)
    OrderResponse place(@AuthenticationPrincipal Jwt jwt,
            @RequestHeader(IdempotentExecutor.HEADER) String idempotencyKey,
            @Valid @RequestBody CreateOrderRequest request) {
        String buyerId = jwt.getSubject();
        return changeAndAdvance(buyerId, idempotencyKey, request,
                () -> orders.place(buyerId, request, new Audit(idempotencyKey, buyerId)));
    }

    @PostMapping("/v1/orders/{id}/confirm-receipt")
    OrderResponse confirmReceipt(@AuthenticationPrincipal Jwt jwt,
            @RequestHeader(IdempotentExecutor.HEADER) String idempotencyKey, @PathVariable UUID id) {
        String buyerId = jwt.getSubject();
        return changeAndAdvance(buyerId, idempotencyKey, new ConfirmReceiptCommand(id),
                () -> orders.confirmReceipt(buyerId, id));
    }

    @PostMapping("/v1/orders/{id}/refund")
    OrderResponse refund(@AuthenticationPrincipal Jwt jwt,
            @RequestHeader(IdempotentExecutor.HEADER) String idempotencyKey, @PathVariable UUID id) {
        String buyerId = jwt.getSubject();
        return changeAndAdvance(buyerId, idempotencyKey, new RefundOrderCommand(id),
                () -> orders.refund(buyerId, id));
    }

    @GetMapping("/v1/orders/{id}")
    OrderResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return orders.get(jwt.getSubject(), id);
    }

    @GetMapping("/v1/orders")
    OrderPage ofBuyer(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) UUID before,
            @RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit) {
        return orders.pageOfBuyer(jwt.getSubject(), before, limit);
    }

    @GetMapping("/v1/sellers/me/orders")
    OrderPage ofSeller(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) UUID before,
            @RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit) {
        return orders.pageOfSeller(jwt.getSubject(), before, limit);
    }

    private OrderResponse changeAndAdvance(String buyerId, String idempotencyKey, Object request,
            Supplier<OrderResponse> change) {
        AtomicBoolean changed = new AtomicBoolean();
        OrderResponse order = idempotent.execute(IdempotencyKeys.scoped(buyerId, idempotencyKey), request,
                OrderResponse.class, () -> {
                    changed.set(true);
                    return change.get();
                });
        if (changed.get()) {
            saga.advance(order.id());
        }
        return orders.get(buyerId, order.id());
    }
}
