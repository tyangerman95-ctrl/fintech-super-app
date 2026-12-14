package com.fintech.bank.transfer;

import com.fintech.bank.account.BankAccountRepository;
import com.fintech.bank.common.Timestamps;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class PaymentEventHandler {

    private static final Logger log = LoggerFactory.getLogger(PaymentEventHandler.class);
    private static final String TRANSFER_NOT_RECORDED = "Transfer for the payment is not recorded";

    private final PaymentEventInbox inbox;
    private final BankAccountRepository accounts;
    private final TransferRepository transfers;
    private final TransferNotifications notifications;
    private final PaymentEventInboxProperties properties;

    PaymentEventHandler(PaymentEventInbox inbox, BankAccountRepository accounts, TransferRepository transfers,
            TransferNotifications notifications, PaymentEventInboxProperties properties) {
        this.inbox = inbox;
        this.accounts = accounts;
        this.transfers = transfers;
        this.notifications = notifications;
        this.properties = properties;
    }

    @Transactional
    void receive(PaymentEvent event) {
        if (accounts.exists(event.payerAccountId()) && inbox.insert(event, Timestamps.now())) {
            attempt(event, 0);
        }
    }

    @Transactional
    void retry(UUID eventId) {
        inbox.lockPending(eventId).ifPresent(entry -> attempt(entry.event(), entry.attempts()));
    }

    private void attempt(PaymentEvent event, int previousAttempts) {
        int attempts = previousAttempts + 1;
        Instant now = Timestamps.now();
        Optional<Transfer> transfer = transfers.findByPaymentId(event.paymentId());
        if (transfer.isPresent()) {
            notifications.requestFor(transfer.get(), event.captured());
            inbox.markProcessed(event.eventId(), attempts, now);
        } else if (attempts >= properties.maxAttempts()) {
            log.error("Payment event {} for payment {} needs attention after {} attempts: {}", event.eventId(),
                    event.paymentId(), attempts, TRANSFER_NOT_RECORDED);
            inbox.markNeedsAttention(event.eventId(), attempts, TRANSFER_NOT_RECORDED);
        } else {
            log.warn("Payment event {} for payment {} postponed, attempt {}: {}", event.eventId(),
                    event.paymentId(), attempts, TRANSFER_NOT_RECORDED);
            inbox.markForRetry(event.eventId(), attempts, TRANSFER_NOT_RECORDED,
                    now.plus(properties.backoffAfter(attempts)));
        }
    }
}
