package com.fintech.bank.transfer;

import com.fintech.bank.common.Timestamps;
import java.util.UUID;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class PaymentEventRetryJob {

    private static final Logger log = LoggerFactory.getLogger(PaymentEventRetryJob.class);

    private final PaymentEventInbox inbox;
    private final PaymentEventHandler handler;
    private final PaymentEventInboxProperties properties;

    PaymentEventRetryJob(PaymentEventInbox inbox, PaymentEventHandler handler,
            PaymentEventInboxProperties properties) {
        this.inbox = inbox;
        this.handler = handler;
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${bank.payment-events.inbox.interval}")
    void retryDueEvents() {
        for (UUID eventId : inbox.claimDue(Timestamps.now(), properties.batchSize(), properties.lease())) {
            try {
                handler.retry(eventId);
            } catch (RuntimeException e) {
                log.error("Payment event {} retry failed", eventId, e);
            }
        }
    }

    @Scheduled(cron = "${bank.payment-events.inbox.cleanup-cron:0 30 * * * *}")
    @SchedulerLock(name = "payment-event-inbox-cleanup", lockAtMostFor = "PT10M")
    void deleteProcessedEvents() {
        int deleted = inbox.deleteProcessedBefore(Timestamps.now().minus(properties.retention()));
        if (deleted > 0) {
            log.info("Deleted {} processed payment events", deleted);
        }
    }
}
