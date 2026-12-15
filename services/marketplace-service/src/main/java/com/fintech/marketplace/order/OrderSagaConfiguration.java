package com.fintech.marketplace.order;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(OrderSagaProperties.class)
class OrderSagaConfiguration {

    static final String METRIC = "marketplace.orders.in.progress";

    OrderSagaConfiguration(OrderRepository orders, MeterRegistry registry) {
        Gauge.builder(METRIC, orders, repository -> repository.countInProgress(false))
                .description("Orders waiting for a platform call")
                .tag("status", "pending")
                .register(registry);
        Gauge.builder(METRIC, orders, repository -> repository.countInProgress(true))
                .description("Orders waiting for a platform call")
                .tag("status", "needs_attention")
                .register(registry);
    }
}
