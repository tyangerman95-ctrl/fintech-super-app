package com.fintech.notification.delivery;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(DeliveryProperties.class)
class DeliveryConfiguration {

    static final String METRIC = "notification.deliveries";

    DeliveryConfiguration(DeliveryRepository deliveries, MeterRegistry registry) {
        for (DeliveryStatus status : new DeliveryStatus[] {
                DeliveryStatus.PENDING, DeliveryStatus.FAILED, DeliveryStatus.UNCERTAIN}) {
            Gauge.builder(METRIC, deliveries, repository -> repository.count(status))
                    .description("Notification deliveries by status")
                    .tag("status", status.name().toLowerCase())
                    .register(registry);
        }
    }
}
