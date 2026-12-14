package com.fintech.notification.delivery;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("notification.delivery")
record DeliveryProperties(Duration interval, int batchSize, Duration lease, int maxAttempts, Duration initialBackoff,
        Duration maxBackoff) {

    Duration backoffAfter(int attempts) {
        Duration backoff = initialBackoff.multipliedBy(1L << Math.min(attempts - 1, 20));
        return backoff.compareTo(maxBackoff) > 0 ? maxBackoff : backoff;
    }
}
