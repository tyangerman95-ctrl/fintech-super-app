package com.fintech.bank.transfer;

import com.fintech.bank.client.Client;
import com.fintech.bank.client.ClientRepository;
import com.fintech.bank.notification.Money;
import com.fintech.bank.notification.NotificationRequest;
import com.fintech.bank.notification.NotificationRequests;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
class TransferNotifications {

    static final String TRANSFER_SENT = "bank.transfer.sent";
    static final String TRANSFER_RECEIVED = "bank.transfer.received";
    static final String TRANSFER_FAILED = "bank.transfer.failed";

    private final ClientRepository clients;
    private final NotificationRequests notifications;

    TransferNotifications(ClientRepository clients, NotificationRequests notifications) {
        this.clients = clients;
        this.notifications = notifications;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    void requestFor(Transfer transfer, boolean captured) {
        Client sender = clients.findById(transfer.clientId()).orElseThrow();
        Client recipient = clients.findById(transfer.recipientClientId()).orElseThrow();
        Map<String, Money> money = Map.of("amount", new Money(transfer.amount(), transfer.currency()));
        if (captured) {
            request(transfer, sender, TRANSFER_SENT, Map.of("recipientName", recipient.displayName()), money);
            request(transfer, recipient, TRANSFER_RECEIVED, Map.of("senderName", sender.displayName()), money);
        } else {
            request(transfer, sender, TRANSFER_FAILED, Map.of("recipientName", recipient.displayName()), money);
        }
    }

    private void request(Transfer transfer, Client client, String template, Map<String, String> params,
            Map<String, Money> money) {
        String key = "bank-transfer-" + transfer.paymentId() + "-" + client.userId() + "-" + template;
        notifications.request(new NotificationRequest(key, client.userId(), template, params, money));
    }
}
