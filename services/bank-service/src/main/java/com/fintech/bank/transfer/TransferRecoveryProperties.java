package com.fintech.bank.transfer;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("bank.transfers.recovery")
record TransferRecoveryProperties(Duration interval, Duration delay, Duration lease, int batchSize, int maxAttempts,
        Duration initialBackoff, Duration maxBackoff) {

    Duration backoffAfter(int attempts) {
        long factor = 1L << Math.min(Math.max(attempts - 1, 0), 20);
        Duration backoff = initialBackoff.multipliedBy(factor);
        return backoff.compareTo(maxBackoff) > 0 ? maxBackoff : backoff;
    }
}
