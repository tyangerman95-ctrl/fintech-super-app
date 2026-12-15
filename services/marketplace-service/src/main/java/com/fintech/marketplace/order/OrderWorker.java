package com.fintech.marketplace.order;

import com.fintech.marketplace.common.Timestamps;
import java.util.Optional;
import java.util.UUID;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class OrderWorker {

    private final OrderRepository orders;
    private final OrderSaga saga;
    private final OrderSagaProperties properties;

    OrderWorker(OrderRepository orders, OrderSaga saga, OrderSagaProperties properties) {
        this.orders = orders;
        this.saga = saga;
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${marketplace.orders.saga.interval}")
    void continueUnfinishedOrders() {
        for (int processed = 0; processed < properties.batchSize(); processed++) {
            Optional<UUID> claimed = orders.claimNextDue(Timestamps.now(), properties.lease());
            if (claimed.isEmpty()) {
                return;
            }
            saga.advance(claimed.get());
        }
    }
}
