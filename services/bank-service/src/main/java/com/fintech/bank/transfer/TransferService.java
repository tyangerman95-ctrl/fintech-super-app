package com.fintech.bank.transfer;

import com.fintech.bank.account.AccountService;
import com.fintech.bank.account.BankAccount;
import com.fintech.bank.client.Client;
import com.fintech.bank.client.ClientRepository;
import com.fintech.bank.common.Audit;
import com.fintech.bank.common.DependencyRejectedException;
import com.fintech.bank.common.Ids;
import com.fintech.bank.common.Timestamps;
import com.fintech.bank.recipient.Recipients;
import com.fintech.idempotency.IdempotencyKeyReusedException;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
class TransferService {

    private final AccountService accounts;
    private final Recipients recipients;
    private final ClientRepository clients;
    private final ProcessingClient processing;
    private final TransferRepository transfers;
    private final TransactionTemplate transaction;
    private final TransferRecoveryProperties recovery;

    TransferService(AccountService accounts, Recipients recipients, ClientRepository clients,
            ProcessingClient processing, TransferRepository transfers, PlatformTransactionManager transactionManager,
            TransferRecoveryProperties recovery) {
        this.accounts = accounts;
        this.recipients = recipients;
        this.clients = clients;
        this.processing = processing;
        this.transfers = transfers;
        this.transaction = new TransactionTemplate(transactionManager);
        this.recovery = recovery;
    }

    static String paymentKey(String idempotencyKey) {
        return "bank-transfer-" + idempotencyKey;
    }

    TransferResponse transferByPhone(Client sender, CreateTransferRequest request, String idempotencyKey,
            Audit audit) {
        Prepared prepared = transaction.execute(status -> prepare(sender, request, idempotencyKey, audit));
        Payment payment = pay(prepared.transfer(), paymentKey(idempotencyKey), audit.actorId());
        Transfer transfer = transaction.execute(status -> attach(prepared.transfer(), payment));
        return TransferResponse.of(transfer, prepared.recipientName(), payment);
    }

    Payment pay(Transfer transfer, String paymentKey, String actorId) {
        try {
            return processing.pay(paymentKey, actorId, transfer.fromAccountId(), transfer.toAccountId(),
                    transfer.amount(), transfer.currency());
        } catch (DependencyRejectedException e) {
            transaction.executeWithoutResult(status -> transfers.deleteAwaitingPayment(transfer.id()));
            throw e;
        }
    }

    Transfer attach(Transfer transfer, Payment payment) {
        if (!transfers.attachPayment(transfer.id(), payment.id())) {
            throw new IllegalStateException("Transfer " + transfer.id() + " is already linked to another payment");
        }
        return transfer.withPayment(payment.id());
    }

    private Prepared prepare(Client sender, CreateTransferRequest request, String idempotencyKey, Audit audit) {
        BankAccount from = accounts.requireOwned(sender, request.fromAccountId());
        Recipients.Recipient recipient = recipients.find(request.phone(), from.currency());
        if (recipient.client().id().equals(sender.id())) {
            throw new SelfTransferException();
        }
        UUID toAccountId = recipient.account().id();
        String recipientName = recipient.client().displayName();

        Transfer transfer = transfers.lockByIdempotencyKey(idempotencyKey)
                .map(existing -> resume(existing, from.id(), toAccountId, request.amount(), idempotencyKey))
                .orElseGet(() -> {
                    Transfer created = new Transfer(Ids.newId(), sender.id(), from.id(), toAccountId,
                            recipient.client().id(), request.amount(), from.currency(), null, Timestamps.now());
                    transfers.insertAwaitingPayment(created, idempotencyKey, recoverAfterDelay(), audit);
                    return created;
                });
        return new Prepared(transfer, recipientName);
    }

    private Transfer resume(Transfer existing, UUID fromAccountId, UUID toAccountId, long amount,
            String idempotencyKey) {
        if (!existing.sameAs(fromAccountId, toAccountId, amount)) {
            throw new IdempotencyKeyReusedException(idempotencyKey);
        }
        transfers.scheduleRecovery(existing.id(), recoverAfterDelay());
        return existing;
    }

    private Instant recoverAfterDelay() {
        return Timestamps.now().plus(recovery.delay());
    }

    @Transactional(readOnly = true)
    TransferResponse get(Client sender, UUID id) {
        Transfer transfer = transfers.findOwned(sender.id(), id).orElseThrow(() -> new TransferNotFoundException(id));
        String recipientName = clients.findById(transfer.recipientClientId()).orElseThrow().displayName();
        if (transfer.awaitsPayment()) {
            return TransferResponse.awaitingPayment(transfer, recipientName);
        }
        return TransferResponse.of(transfer, recipientName, processing.get(transfer.paymentId()));
    }

    private record Prepared(Transfer transfer, String recipientName) {
    }
}
