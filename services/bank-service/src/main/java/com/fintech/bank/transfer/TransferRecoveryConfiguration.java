package com.fintech.bank.transfer;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(TransferRecoveryProperties.class)
class TransferRecoveryConfiguration {

    static final String METRIC = "bank.transfers.awaiting.payment";

    TransferRecoveryConfiguration(TransferRepository transfers, MeterRegistry registry) {
        Gauge.builder(METRIC, transfers, repository -> repository.countAwaitingPayment(false))
                .description("Transfers whose payment is not confirmed yet")
                .tag("status", "pending")
                .register(registry);
        Gauge.builder(METRIC, transfers, repository -> repository.countAwaitingPayment(true))
                .description("Transfers whose payment is not confirmed yet")
                .tag("status", "needs_attention")
                .register(registry);
    }
}
