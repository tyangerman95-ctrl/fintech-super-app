package com.fintech.bank.account;

import com.fintech.bank.client.Client;
import com.fintech.bank.common.Audit;
import com.fintech.bank.common.Timestamps;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final BankAccountRepository accounts;
    private final AccountsClient platform;

    AccountService(BankAccountRepository accounts, AccountsClient platform) {
        this.accounts = accounts;
        this.platform = platform;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public AccountResponse open(Client client, OpenAccountRequest request, String scopedKey, Audit audit) {
        PlatformAccount opened = platform.openCustomerAccount("bank-open-account-" + scopedKey, audit.actorId(),
                request.currency());
        BankAccount account = new BankAccount(opened.id(), client.id(), opened.currency(), Timestamps.now());
        accounts.insert(account, audit);
        return AccountResponse.of(account, opened);
    }

    public List<AccountResponse> list(Client client) {
        return accounts.findByClient(client.id()).stream()
                .map(account -> AccountResponse.of(account, platform.get(account.id())))
                .toList();
    }

    public AccountResponse get(Client client, UUID id) {
        BankAccount account = requireOwned(client, id);
        return AccountResponse.of(account, platform.get(account.id()));
    }

    public BankAccount requireOwned(Client client, UUID id) {
        return accounts.findOwned(client.id(), id).orElseThrow(() -> new AccountNotFoundException(id));
    }
}
