package com.fintech.bank.transfer;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PaymentEventInboxProperties.class)
class PaymentEventInboxConfiguration {

    static final String METRIC = "bank.payment.events";

    PaymentEventInboxConfiguration(PaymentEventInbox inbox, MeterRegistry registry) {
        for (String status : new String[] {PaymentEventInbox.PENDING, PaymentEventInbox.NEEDS_ATTENTION}) {
            Gauge.builder(METRIC, inbox, value -> value.count(status))
                    .description("Payment events in the bank inbox by status")
                    .tag("status", status.toLowerCase())
                    .register(registry);
        }
    }
}
