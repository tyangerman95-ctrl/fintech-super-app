package com.fintech.processing.refund;

import com.fintech.processing.common.SagaProperties;
import java.util.UUID;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class RefundRetryJob {

    private static final Logger log = LoggerFactory.getLogger(RefundRetryJob.class);

    private final RefundRepository refunds;
    private final RefundSaga saga;
    private final SagaProperties properties;

    RefundRetryJob(RefundRepository refunds, RefundSaga saga, SagaProperties properties) {
        this.refunds = refunds;
        this.saga = saga;
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${processing.saga.retry-interval}")
    @SchedulerLock(name = "refund-saga-retry", lockAtMostFor = "PT5M")
    void continueDueRefunds() {
        for (UUID id : refunds.claimDue(properties.batchSize(), properties.leaseSeconds())) {
            try {
                saga.advance(id);
            } catch (RuntimeException e) {
                log.error("Refund {} saga step failed", id, e);
            }
        }
    }
}
