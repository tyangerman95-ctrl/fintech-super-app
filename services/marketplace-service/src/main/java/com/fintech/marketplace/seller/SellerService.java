package com.fintech.marketplace.seller;

import com.fintech.marketplace.common.Audit;
import com.fintech.marketplace.common.Ids;
import com.fintech.marketplace.common.Timestamps;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class SellerService {

    private final SellerRepository sellers;
    private final AccountsClient accounts;
    private final SettlementAccounts settlementAccounts;

    SellerService(SellerRepository sellers, AccountsClient accounts, SettlementAccounts settlementAccounts) {
        this.sellers = sellers;
        this.accounts = accounts;
        this.settlementAccounts = settlementAccounts;
    }

    SellerResponse register(String userId, RegisterSellerRequest request, Audit audit) {
        if (sellers.findByUser(userId).isPresent()) {
            throw new SellerAlreadyRegisteredException();
        }
        PlatformAccount payout = accounts.get(request.payoutAccountId());
        if (!payout.belongsToCustomer()) {
            throw new InvalidPayoutAccountException(payout.id());
        }
        settlementAccounts.ensureOpened(payout.currency());
        PlatformAccount escrow = accounts.open("marketplace-escrow-" + userId + "-" + payout.currency(), userId,
                PlatformAccount.CUSTOMER, payout.currency());

        Seller seller = new Seller(Ids.newId(), userId, request.shopName(), payout.currency(), escrow.id(),
                payout.id(), Timestamps.now());
        if (!sellers.insert(seller, audit)) {
            throw new SellerAlreadyRegisteredException();
        }
        return SellerResponse.from(seller);
    }

    public Seller requireByUser(String userId) {
        return sellers.findByUser(userId).orElseThrow(SellerNotRegisteredException::new);
    }

    public Seller get(UUID id) {
        return sellers.findById(id).orElseThrow();
    }
}
