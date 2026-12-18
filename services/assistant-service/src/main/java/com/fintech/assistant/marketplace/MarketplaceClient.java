package com.fintech.assistant.marketplace;

import com.fintech.assistant.access.UserAccess;
import com.fintech.assistant.common.RemoteCalls;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class MarketplaceClient {

    static final String SERVICE = "marketplace-service";

    private final MarketplaceApi api;
    private final RemoteCalls remote;

    MarketplaceClient(MarketplaceApi api, RemoteCalls remote) {
        this.api = api;
        this.remote = remote;
    }

    public List<MarketplaceOrder> lastOrders(UserAccess user, int limit) {
        return remote.call(SERVICE, () -> api.orders(user.authorizationFor(SERVICE), limit)).orders();
    }
}
