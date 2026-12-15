package com.fintech.acquiring;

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

@Provider("acquiring-sim")
@PactFolder("../../contracts")
class ContractVerificationTest extends AcquiringIntegrationTest {

    @BeforeEach
    void target(PactVerificationContext context) {
        context.setTarget(new HttpTestTarget("localhost", port));
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void honoursConsumerContracts(PactVerificationContext context, HttpRequest request) {
        request.setHeader(HttpHeaders.AUTHORIZATION, "Bearer " + MERCHANT_TOKEN);
        context.verifyInteraction();
    }

    @State("a captured card payment exists")
    Map<String, Object> capturedCardPayment() {
        return Map.of("cardPaymentId", charge("tok_success", 24_000).text("id"));
    }
}
