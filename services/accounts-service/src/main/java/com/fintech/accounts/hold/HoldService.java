package com.fintech.accounts.hold;

import com.fintech.accounts.account.Account;
import com.fintech.accounts.account.AccountNotFoundException;
import com.fintech.accounts.account.AccountRepository;
import com.fintech.accounts.common.Audit;
import com.fintech.accounts.common.Ids;
import com.fintech.accounts.ledger.LedgerService;
import com.fintech.accounts.ledger.LedgerTransactionResponse;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HoldService {

    private final HoldRepository holds;
    private final AccountRepository accounts;
    private final LedgerService ledger;

    public HoldService(HoldRepository holds, AccountRepository accounts, LedgerService ledger) {
        this.holds = holds;
        this.accounts = accounts;
        this.ledger = ledger;
    }

    @Transactional
    public HoldResponse create(CreateHoldRequest request, Audit audit) {
        Account account = lockAccount(request.accountId());
        account.requireCurrency(request.currency());
        account.requireCanSpend(request.amount());

        accounts.changeBalances(account.id(), 0, request.amount());
        Hold hold = new Hold(Ids.newId(), account.id(), request.amount(), request.currency(), HoldStatus.ACTIVE, null);
        holds.insert(hold, audit);
        return HoldResponse.from(hold);
    }

    @Transactional
    public HoldResponse capture(CaptureHoldCommand command, Audit audit) {
        Hold hold = lockHold(command.holdId());
        hold.requireActive();

        LedgerTransactionResponse transaction = ledger.postHeldFunds(hold.id(), hold.accountId(),
                command.creditAccountId(), hold.amount(), hold.currency(), audit);
        holds.updateStatus(hold.id(), HoldStatus.CAPTURED);
        return HoldResponse.from(hold.captured(transaction.id()));
    }

    @Transactional
    public HoldResponse release(ReleaseHoldCommand command) {
        Hold hold = lockHold(command.holdId());
        hold.requireActive();

        lockAccount(hold.accountId());
        accounts.changeBalances(hold.accountId(), 0, -hold.amount());
        holds.updateStatus(hold.id(), HoldStatus.RELEASED);
        return HoldResponse.from(hold.released());
    }

    @Transactional(readOnly = true)
    public HoldResponse get(UUID id) {
        return HoldResponse.from(holds.findById(id).orElseThrow(() -> new HoldNotFoundException(id)));
    }

    private Hold lockHold(UUID id) {
        return holds.lock(id).orElseThrow(() -> new HoldNotFoundException(id));
    }

    private Account lockAccount(UUID id) {
        Account account = accounts.lockInIdOrder(List.of(id)).get(id);
        if (account == null) {
            throw new AccountNotFoundException(id);
        }
        return account;
    }
}
