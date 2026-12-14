package com.fintech.bank.transfer;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("bank.payment-events.inbox")
record PaymentEventInboxProperties(Duration interval, int batchSize, Duration lease, int maxAttempts,
        Duration initialBackoff, Duration maxBackoff, Duration retention) {

    Duration backoffAfter(int attempts) {
        Duration backoff = initialBackoff.multipliedBy(1L << Math.min(attempts - 1, 20));
        return backoff.compareTo(maxBackoff) > 0 ? maxBackoff : backoff;
    }
}
