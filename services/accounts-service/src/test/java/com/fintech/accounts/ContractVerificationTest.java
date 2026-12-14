package com.fintech.accounts;

import au.com.dius.pact.provider.PactVerifyProvider;
import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.MessageTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.hc.core5.http.HttpRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.http.HttpHeaders;

@Provider("accounts-service")
@PactFolder("../../contracts")
class ContractVerificationTest extends AccountsIntegrationTest {

    private UUID postedAccount;

    @BeforeEach
    void target(PactVerificationContext context) {
        context.setTarget(new HttpTestTarget("localhost", port));
        context.addAdditionalTarget(new MessageTestTarget(List.of(getClass().getPackageName())));
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void honoursConsumerContracts(PactVerificationContext context, HttpRequest request) {
        if (request != null) {
            request.setHeader(HttpHeaders.AUTHORIZATION, "Bearer " + SERVICE_TOKEN);
        }
        context.verifyInteraction();
    }

    @State("a customer account exists")
    Map<String, Object> customerAccount() {
        return Map.of("accountId", openAccount("CUSTOMER").toString());
    }

    @State("the bank funding account and a customer account exist")
    Map<String, Object> fundingAndCustomerAccounts() {
        return Map.of(
                "fundingAccountId", openAccount("SYSTEM").toString(),
                "accountId", openAccount("CUSTOMER").toString());
    }

    @State("a ledger transaction was posted")
    void ledgerTransactionPosted() {
        postedAccount = openFundedAccount(1_250_000);
    }

    @PactVerifyProvider("an entry posted event")
    String entryPosted() {
        return jdbc.sql("""
                        SELECT message FROM outbox
                        WHERE event_type = 'EntryPosted' AND event_key = :accountId
                        ORDER BY position DESC
                        LIMIT 1
                        """)
                .param("accountId", postedAccount.toString())
                .query(String.class)
                .single();
    }
}
