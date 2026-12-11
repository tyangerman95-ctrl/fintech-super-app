package com.fintech.accounts;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class HoldLifecycleTest extends AccountsIntegrationTest {

    @Test
    void holdReservesFundsWithoutMovingThem() {
        UUID account = openFundedAccount(1_000);

        assertThat(createHold(account, 300).status()).isEqualTo(201);

        JsonNode state = account(account);
        assertThat(state.get("balance").asLong()).isEqualTo(1_000);
        assertThat(state.get("heldAmount").asLong()).isEqualTo(300);
        assertThat(state.get("availableBalance").asLong()).isEqualTo(700);
    }

    @Test
    void captureMovesHeldFundsToCreditAccount() {
        UUID payer = openFundedAccount(1_000);
        UUID payee = openAccount("CUSTOMER");
        UUID hold = holdId(createHold(payer, 300));

        ApiResponse captured = capture(hold, payee);

        assertThat(captured.status()).isEqualTo(200);
        assertThat(captured.body().get("status").asString()).isEqualTo("CAPTURED");
        assertThat(captured.body().get("ledgerTransactionId").isNull()).isFalse();
        assertThat(account(payer).get("balance").asLong()).isEqualTo(700);
        assertThat(account(payer).get("heldAmount").asLong()).isZero();
        assertThat(account(payee).get("balance").asLong()).isEqualTo(300);
        assertThat(get("/v1/holds/" + hold).body().get("ledgerTransactionId"))
                .isEqualTo(captured.body().get("ledgerTransactionId"));
        assertLedgerIsBalanced();
    }

    @Test
    void releaseRestoresAvailableBalance() {
        UUID account = openFundedAccount(1_000);
        UUID hold = holdId(createHold(account, 400));

        ApiResponse released = post("/v1/holds/" + hold + "/release", Map.of());

        assertThat(released.status()).isEqualTo(200);
        assertThat(released.body().get("status").asString()).isEqualTo("RELEASED");
        assertThat(account(account).get("availableBalance").asLong()).isEqualTo(1_000);
    }

    @Test
    void finishedHoldCannotBeCapturedOrReleasedAgain() {
        UUID payer = openFundedAccount(1_000);
        UUID payee = openAccount("CUSTOMER");
        UUID hold = holdId(createHold(payer, 100));
        capture(hold, payee);

        assertThat(capture(hold, payee).status()).isEqualTo(409);
        assertThat(post("/v1/holds/" + hold + "/release", Map.of()).status()).isEqualTo(409);
    }

    @Test
    void holdAboveAvailableBalanceIsRejected() {
        UUID account = openFundedAccount(100);

        assertThat(createHold(account, 101).status()).isEqualTo(422);
    }

    @Test
    void invalidRequestsAreRejected() {
        UUID account = openFundedAccount(100);

        ApiResponse wrongCurrency = post("/v1/holds", Map.of("accountId", account, "amount", 10, "currency", "USD"));
        ApiResponse unknownAccount = createHold(UUID.randomUUID(), 10);
        ApiResponse zeroAmount = createHold(account, 0);
        ApiResponse captureToSameAccount = capture(holdId(createHold(account, 10)), account);

        assertThat(wrongCurrency.status()).isEqualTo(422);
        assertThat(unknownAccount.status()).isEqualTo(404);
        assertThat(zeroAmount.status()).isEqualTo(400);
        assertThat(captureToSameAccount.status()).isEqualTo(422);
    }

    @Test
    void entriesAreListedNewestFirst() {
        UUID payer = openFundedAccount(1_000);
        UUID payee = openAccount("CUSTOMER");
        transfer(payer, payee, 100);
        transfer(payer, payee, 200);

        JsonNode entries = get("/v1/accounts/" + payee + "/entries").body();

        assertThat(entries).hasSize(2);
        assertThat(entries.get(0).get("amount").asLong()).isEqualTo(200);
        assertThat(entries.get(0).get("direction").asString()).isEqualTo("CREDIT");
        assertThat(entries.get(1).get("amount").asLong()).isEqualTo(100);
    }

    private ApiResponse capture(UUID hold, UUID creditAccount) {
        return post("/v1/holds/" + hold + "/capture", Map.of("creditAccountId", creditAccount));
    }

    private UUID holdId(ApiResponse response) {
        assertThat(response.status()).isEqualTo(201);
        return UUID.fromString(response.body().get("id").asString());
    }
}
