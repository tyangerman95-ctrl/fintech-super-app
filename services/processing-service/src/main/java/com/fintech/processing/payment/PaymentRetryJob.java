package com.fintech.processing.payment;

import com.fintech.processing.common.SagaProperties;
import java.util.UUID;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class PaymentRetryJob {

    private static final Logger log = LoggerFactory.getLogger(PaymentRetryJob.class);

    private final PaymentRepository payments;
    private final PaymentSaga saga;
    private final SagaProperties properties;

    PaymentRetryJob(PaymentRepository payments, PaymentSaga saga, SagaProperties properties) {
        this.payments = payments;
        this.saga = saga;
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${processing.saga.retry-interval}")
    @SchedulerLock(name = "payment-saga-retry", lockAtMostFor = "PT5M")
    void continueDuePayments() {
        for (UUID id : payments.claimDue(properties.batchSize(), properties.leaseSeconds())) {
            try {
                saga.advance(id);
            } catch (RuntimeException e) {
                log.error("Payment {} saga step failed", id, e);
            }
        }
    }
}
