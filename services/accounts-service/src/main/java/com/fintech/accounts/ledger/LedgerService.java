package com.fintech.accounts.ledger;

import com.fintech.accounts.account.Account;
import com.fintech.accounts.account.AccountNotFoundException;
import com.fintech.accounts.account.AccountRepository;
import com.fintech.accounts.account.AccountService;
import com.fintech.accounts.common.Audit;
import com.fintech.accounts.common.Ids;
import com.fintech.accounts.common.Timestamps;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LedgerService {

    private final AccountRepository accounts;
    private final AccountService accountService;
    private final LedgerRepository ledger;
    private final AccountEvents events;

    LedgerService(AccountRepository accounts, AccountService accountService, LedgerRepository ledger,
            AccountEvents events) {
        this.accounts = accounts;
        this.accountService = accountService;
        this.ledger = ledger;
        this.events = events;
    }

    @Transactional
    public LedgerTransactionResponse post(PostLedgerTransactionRequest request, Audit audit) {
        requireDifferent(request.debitAccountId(), request.creditAccountId());
        Map<UUID, Account> locked = accounts.lockInIdOrder(List.of(request.debitAccountId(), request.creditAccountId()));
        Account debit = require(locked, request.debitAccountId());
        Account credit = require(locked, request.creditAccountId());
        debit.requireCurrency(request.currency());
        credit.requireCurrency(request.currency());
        debit.requireCanSpend(request.amount());

        accounts.changeBalances(debit.id(), -request.amount(), 0);
        accounts.changeBalances(credit.id(), request.amount(), 0);
        return write(debit.id(), credit.id(), request.amount(), request.currency(), null, audit);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public LedgerTransactionResponse postHeldFunds(UUID holdId, UUID debitAccountId, UUID creditAccountId,
            long amount, String currency, Audit audit) {
        requireDifferent(debitAccountId, creditAccountId);
        Map<UUID, Account> locked = accounts.lockInIdOrder(List.of(debitAccountId, creditAccountId));
        require(locked, debitAccountId);
        Account credit = require(locked, creditAccountId);
        credit.requireCurrency(currency);

        accounts.changeBalances(debitAccountId, -amount, -amount);
        accounts.changeBalances(creditAccountId, amount, 0);
        return write(debitAccountId, creditAccountId, amount, currency, holdId, audit);
    }

    @Transactional(readOnly = true)
    public List<EntryResponse> entries(UUID accountId, UUID before, int limit) {
        accountService.requireExists(accountId);
        return ledger.findEntries(accountId, before, limit);
    }

    private LedgerTransactionResponse write(UUID debitAccountId, UUID creditAccountId, long amount, String currency,
            UUID holdId, Audit audit) {
        UUID transactionId = Ids.newId();
        Instant createdAt = Timestamps.now();
        ledger.insertTransaction(transactionId, holdId, createdAt, audit);
        postEntry(transactionId, debitAccountId, creditAccountId, EntryDirection.DEBIT, amount, currency, createdAt);
        postEntry(transactionId, creditAccountId, debitAccountId, EntryDirection.CREDIT, amount, currency, createdAt);
        return new LedgerTransactionResponse(transactionId, debitAccountId, creditAccountId, amount, currency, holdId,
                createdAt);
    }

    private void postEntry(UUID transactionId, UUID accountId, UUID counterpartyAccountId, EntryDirection direction,
            long amount, String currency, Instant createdAt) {
        UUID entryId = Ids.newId();
        ledger.insertEntry(entryId, transactionId, accountId, direction, amount, currency, createdAt);
        events.entryPosted(new EntryPostedEvent(entryId, accountId, counterpartyAccountId, transactionId, direction,
                amount, currency, createdAt));
    }

    private static void requireDifferent(UUID debitAccountId, UUID creditAccountId) {
        if (debitAccountId.equals(creditAccountId)) {
            throw new SameAccountException(debitAccountId);
        }
    }

    private static Account require(Map<UUID, Account> locked, UUID id) {
        Account account = locked.get(id);
        if (account == null) {
            throw new AccountNotFoundException(id);
        }
        return account;
    }
}
