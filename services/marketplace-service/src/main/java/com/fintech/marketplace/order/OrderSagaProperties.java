package com.fintech.marketplace.order;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("marketplace.orders.saga")
record OrderSagaProperties(Duration interval, Duration lease, int batchSize, int maxAttempts, Duration initialBackoff,
        Duration maxBackoff) {

    Duration backoffAfter(int attempts) {
        long factor = 1L << Math.min(Math.max(attempts - 1, 0), 20);
        Duration backoff = initialBackoff.multipliedBy(factor);
        return backoff.compareTo(maxBackoff) > 0 ? maxBackoff : backoff;
    }
}
