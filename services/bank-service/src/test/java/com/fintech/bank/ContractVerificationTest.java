package com.fintech.bank;

import static org.awaitility.Awaitility.await;

import au.com.dius.pact.provider.PactVerifyProvider;
import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.MessageTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.hc.core5.http.HttpRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.http.HttpHeaders;
import tools.jackson.databind.JsonNode;

@Provider("bank-service")
@PactFolder("../../contracts")
class ContractVerificationTest extends BankIntegrationTest {

    private User sender;
    private User recipient;

    @BeforeEach
    void target(PactVerificationContext context) {
        context.setTarget(new HttpTestTarget("localhost", port));
        context.addAdditionalTarget(new MessageTestTarget(List.of(getClass().getPackageName())));
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void honoursConsumerContracts(PactVerificationContext context, HttpRequest request) {
        if (request != null) {
            request.setHeader(HttpHeaders.AUTHORIZATION, "Bearer " + sender.token());
        }
        context.verifyInteraction();
    }

    @State("a transfer between two bank clients was captured")
    void capturedTransfer() {
        finishedTransfer("CAPTURED", "PaymentCaptured");
    }

    @State("a transfer between two bank clients failed")
    void failedTransfer() {
        finishedTransfer("FAILED", "PaymentFailed");
    }

    @State("a bank client sent a transfer on 10 December 2026")
    Map<String, Object> clientWithATransfer() {
        sender = onboarded("Alice", "Smith");
        UUID account = openAccount(sender);
        stubBalance(account, 1_250_000);
        publishEntryPosted(account, openAccount(onboarded("Bob", "Brown")), "DEBIT", 900_000, "2026-12-10T10:00:00Z");
        await().atMost(Duration.ofSeconds(15)).until(() -> !getJson(sender, "/v1/accounts/" + account + "/statement")
                .body().get("lines").isEmpty());
        return Map.of("accountId", account.toString());
    }

    @State("the user is not a bank client")
    void notABankClient() {
        sender = newUser();
    }

    @PactVerifyProvider("a transfer sent notification request")
    String transferSent() {
        return request(sender, "bank.transfer.sent");
    }

    @PactVerifyProvider("a transfer received notification request")
    String transferReceived() {
        return request(recipient, "bank.transfer.received");
    }

    @PactVerifyProvider("a transfer failed notification request")
    String transferFailed() {
        return request(sender, "bank.transfer.failed");
    }

    private void finishedTransfer(String status, String eventType) {
        sender = onboarded("Alice", "Smith");
        recipient = onboarded("Bob", "Brown");
        UUID senderAccount = openAccount(sender);
        UUID recipientAccount = openAccount(recipient);
        UUID paymentId = transfer(sender, senderAccount, recipient, 1_250_000, status);
        publishPaymentEvent(eventType, paymentId, senderAccount, recipientAccount, 1_250_000, Instant.now());
        await().atMost(Duration.ofSeconds(15)).until(() -> !notificationRequests(sender.id()).isEmpty());
    }

    private String request(User user, String template) {
        return notificationRequests(user.id()).stream()
                .filter(envelope -> template.equals(envelope.get("payload").get("template").asString()))
                .map(JsonNode::toString)
                .findFirst()
                .orElseThrow();
    }
}
