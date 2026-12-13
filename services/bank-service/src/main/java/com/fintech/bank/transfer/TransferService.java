package com.fintech.bank.transfer;

import com.fintech.bank.account.AccountService;
import com.fintech.bank.account.BankAccount;
import com.fintech.bank.client.Client;
import com.fintech.bank.client.ClientRepository;
import com.fintech.bank.common.Audit;
import com.fintech.bank.common.Ids;
import com.fintech.bank.common.Timestamps;
import com.fintech.bank.recipient.Recipients;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
class TransferService {

    private final AccountService accounts;
    private final Recipients recipients;
    private final ClientRepository clients;
    private final ProcessingClient processing;
    private final TransferRepository transfers;

    TransferService(AccountService accounts, Recipients recipients, ClientRepository clients,
            ProcessingClient processing, TransferRepository transfers) {
        this.accounts = accounts;
        this.recipients = recipients;
        this.clients = clients;
        this.processing = processing;
        this.transfers = transfers;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    TransferResponse transferByPhone(Client sender, CreateTransferRequest request, String scopedKey, Audit audit) {
        BankAccount from = accounts.requireOwned(sender, request.fromAccountId());
        Recipients.Recipient recipient = recipients.find(request.phone(), from.currency());
        if (recipient.client().id().equals(sender.id())) {
            throw new SelfTransferException();
        }

        Payment payment = processing.pay("bank-transfer-" + scopedKey, audit.actorId(), from.id(),
                recipient.account().id(), request.amount(), from.currency());
        Transfer transfer = new Transfer(Ids.newId(), sender.id(), from.id(), recipient.account().id(),
                recipient.client().id(), request.amount(), from.currency(), payment.id(), Timestamps.now());
        transfers.insert(transfer, audit);
        return TransferResponse.of(transfer, recipient.client().displayName(), payment);
    }

    @Transactional(readOnly = true)
    TransferResponse get(Client sender, UUID id) {
        Transfer transfer = transfers.findOwned(sender.id(), id).orElseThrow(() -> new TransferNotFoundException(id));
        String recipientName = clients.findById(transfer.recipientClientId()).orElseThrow().displayName();
        return TransferResponse.of(transfer, recipientName, processing.get(transfer.paymentId()));
    }
}
