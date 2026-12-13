package com.fintech.bank.recipient;

import com.fintech.bank.account.BankAccount;
import com.fintech.bank.account.BankAccountRepository;
import com.fintech.bank.client.Client;
import com.fintech.bank.client.ClientRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class Recipients {

    private final ClientRepository clients;
    private final BankAccountRepository accounts;

    Recipients(ClientRepository clients, BankAccountRepository accounts) {
        this.clients = clients;
        this.accounts = accounts;
    }

    @Transactional(readOnly = true)
    public Recipient find(String phone, String currency) {
        Client client = clients.findByPhone(phone).orElseThrow(RecipientNotFoundException::new);
        BankAccount account = accounts.findPrimary(client.id(), currency)
                .orElseThrow(RecipientNotFoundException::new);
        return new Recipient(client, account);
    }

    public record Recipient(Client client, BankAccount account) {
    }
}
