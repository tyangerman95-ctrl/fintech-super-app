package com.fintech.processing.common;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("processing.saga")
public record SagaProperties(Duration lease, Duration backoffBase, Duration backoffMax, int batchSize) {

    public double leaseSeconds() {
        return seconds(lease);
    }

    public double backoffBaseSeconds() {
        return seconds(backoffBase);
    }

    public double backoffMaxSeconds() {
        return seconds(backoffMax);
    }

    private static double seconds(Duration duration) {
        return duration.toMillis() / 1000.0;
    }
}
