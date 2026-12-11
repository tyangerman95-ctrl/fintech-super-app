package com.fintech.accounts.account;

import com.fintech.accounts.common.Audit;
import com.fintech.accounts.common.Ids;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final AccountRepository accounts;

    public AccountService(AccountRepository accounts) {
        this.accounts = accounts;
    }

    @Transactional
    public AccountResponse open(OpenAccountRequest request, Audit audit) {
        Account account = new Account(Ids.newId(), request.type(), request.currency(), 0, 0);
        accounts.insert(account, audit);
        return AccountResponse.from(account);
    }

    @Transactional(readOnly = true)
    public AccountResponse get(UUID id) {
        return AccountResponse.from(accounts.findById(id).orElseThrow(() -> new AccountNotFoundException(id)));
    }

    @Transactional(readOnly = true)
    public void requireExists(UUID id) {
        if (accounts.findById(id).isEmpty()) {
            throw new AccountNotFoundException(id);
        }
    }
}
