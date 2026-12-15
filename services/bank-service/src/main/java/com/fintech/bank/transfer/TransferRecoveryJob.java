package com.fintech.bank.transfer;

import com.fintech.bank.common.DependencyRejectedException;
import com.fintech.bank.common.Timestamps;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Component
class TransferRecoveryJob {

    private static final Logger log = LoggerFactory.getLogger(TransferRecoveryJob.class);

    private final TransferRepository transfers;
    private final TransferService service;
    private final TransferRecoveryProperties properties;
    private final TransactionTemplate transaction;

    TransferRecoveryJob(TransferRepository transfers, TransferService service, TransferRecoveryProperties properties,
            PlatformTransactionManager transactionManager) {
        this.transfers = transfers;
        this.service = service;
        this.properties = properties;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    @Scheduled(fixedDelayString = "${bank.transfers.recovery.interval}")
    void recoverTransfersAwaitingPayment() {
        for (AwaitingTransfer awaiting : transfers.claimDueForRecovery(Timestamps.now(), properties.batchSize(),
                properties.lease())) {
            recover(awaiting);
        }
    }

    private void recover(AwaitingTransfer awaiting) {
        Transfer transfer = awaiting.transfer();
        try {
            Payment payment = service.pay(transfer, awaiting.paymentKey(), awaiting.actorId());
            transaction.executeWithoutResult(status -> service.attach(transfer, payment));
            log.info("Transfer {} recovered with payment {} in status {}", transfer.id(), payment.id(),
                    payment.status());
        } catch (DependencyRejectedException e) {
            log.warn("Transfer {} was rejected by processing and removed: {}", transfer.id(), e.getMessage());
        } catch (RuntimeException e) {
            if (awaiting.recoveryAttempts() >= properties.maxAttempts()) {
                transfers.parkForAttention(transfer.id());
                log.error("Transfer {} has no confirmed payment after {} attempts and needs attention",
                        transfer.id(), awaiting.recoveryAttempts(), e);
            } else {
                transfers.scheduleRecovery(transfer.id(),
                        Timestamps.now().plus(properties.backoffAfter(awaiting.recoveryAttempts())));
                log.warn("Transfer {} payment is still unknown after attempt {}, will retry", transfer.id(),
                        awaiting.recoveryAttempts(), e);
            }
        }
    }
}
