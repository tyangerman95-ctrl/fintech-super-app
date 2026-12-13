package com.fintech.accounts;

import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import java.util.Map;
import org.apache.hc.core5.http.HttpRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.http.HttpHeaders;

@Provider("accounts-service")
@PactFolder("../../contracts")
class ContractVerificationTest extends AccountsIntegrationTest {

    @BeforeEach
    void target(PactVerificationContext context) {
        context.setTarget(new HttpTestTarget("localhost", port));
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void honoursConsumerContracts(PactVerificationContext context, HttpRequest request) {
        request.setHeader(HttpHeaders.AUTHORIZATION, "Bearer " + SERVICE_TOKEN);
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
}
