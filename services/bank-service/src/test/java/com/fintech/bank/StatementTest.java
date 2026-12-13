package com.fintech.bank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.github.f4b6a3.uuid.UuidCreator;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class StatementTest extends BankIntegrationTest {

    @Test
    void buildsStatementFromAccountEvents() {
        User alice = onboarded("Alice", "Smith");
        User bob = onboarded("Bob", "Brown");
        UUID alicesAccount = openAccount(alice);
        UUID bobsAccount = openAccount(bob);
        UUID unknownAccount = UUID.randomUUID();

        publishEntryPosted(alicesAccount, unknownAccount, "CREDIT", 50_000);
        publishEntryPosted(alicesAccount, bobsAccount, "DEBIT", 12_000);
        publishEntryPosted(bobsAccount, alicesAccount, "CREDIT", 12_000);
        publishEntryPosted(unknownAccount, alicesAccount, "DEBIT", 50_000);

        List<JsonNode> alicesLines = awaitLines(alice, alicesAccount, 2);
        assertThat(alicesLines.get(0).get("type").asString()).isEqualTo("TRANSFER_OUT");
        assertThat(alicesLines.get(0).get("description").asString()).isEqualTo("Transfer to Bob B.");
        assertThat(alicesLines.get(0).get("amount").asLong()).isEqualTo(12_000);
        assertThat(alicesLines.get(1).get("type").asString()).isEqualTo("INCOMING_PAYMENT");

        List<JsonNode> bobsLines = awaitLines(bob, bobsAccount, 1);
        assertThat(bobsLines.get(0).get("description").asString()).isEqualTo("Transfer from Alice S.");
        assertThat(jdbc.sql("SELECT count(*) FROM statement_lines WHERE account_id = :id")
                .param("id", unknownAccount).query(Integer.class).single()).isZero();
    }

    @Test
    void duplicateEventsDoNotDuplicateLines() {
        User alice = onboarded("Alice", "Smith");
        UUID account = openAccount(alice);
        String event = envelope("EntryPosted", Map.of(
                "entryId", UuidCreator.getTimeOrderedEpoch().toString(),
                "accountId", account.toString(),
                "counterpartyAccountId", UUID.randomUUID().toString(),
                "ledgerTransactionId", UUID.randomUUID().toString(),
                "direction", "CREDIT",
                "amount", 700,
                "currency", CURRENCY,
                "postedAt", "2026-12-13T10:00:00Z"));

        publish(account.toString(), event);
        publish(account.toString(), event);
        publishEntryPosted(account, UUID.randomUUID(), "CREDIT", 800);

        awaitLines(alice, account, 2);
        assertThat(jdbc.sql("SELECT count(*) FROM statement_lines WHERE account_id = :id").param("id", account)
                .query(Integer.class).single()).isEqualTo(2);
    }

    @Test
    void skipsMalformedAndUnknownEvents() {
        User alice = onboarded("Alice", "Smith");
        UUID account = openAccount(alice);

        publish(account.toString(), "not json");
        publish(account.toString(), envelope("AccountFrozen", Map.of("accountId", account.toString())));
        publishEntryPosted(account, UUID.randomUUID(), "CREDIT", 900);

        List<JsonNode> lines = awaitLines(alice, account, 1);
        assertThat(lines.getFirst().get("amount").asLong()).isEqualTo(900);
    }

    @Test
    void pagesThroughStatementNewestFirst() {
        User alice = onboarded("Alice", "Smith");
        UUID account = openAccount(alice);
        for (int amount = 1; amount <= 5; amount++) {
            publishEntryPosted(account, UUID.randomUUID(), "CREDIT", amount);
        }
        awaitLines(alice, account, 5);

        ApiResponse firstPage = getJson(alice, "/v1/accounts/" + account + "/statement?limit=3");
        String nextBefore = firstPage.body().get("nextBefore").asString();
        ApiResponse secondPage = getJson(alice, "/v1/accounts/" + account + "/statement?limit=3&before=" + nextBefore);

        assertThat(amounts(firstPage)).containsExactly(5L, 4L, 3L);
        assertThat(amounts(secondPage)).containsExactly(2L, 1L);
        assertThat(secondPage.body().get("nextBefore").isNull()).isTrue();
    }

    private List<JsonNode> awaitLines(User user, UUID account, int expected) {
        await().atMost(Duration.ofSeconds(15)).until(() -> lines(user, account).size() >= expected);
        List<JsonNode> lines = lines(user, account);
        assertThat(lines).hasSize(expected);
        return lines;
    }

    private List<JsonNode> lines(User user, UUID account) {
        ApiResponse response = getJson(user, "/v1/accounts/" + account + "/statement");
        assertThat(response.status()).isEqualTo(200);
        return response.body().get("lines").valueStream().toList();
    }

    private static List<Long> amounts(ApiResponse page) {
        return page.body().get("lines").valueStream().map(line -> line.get("amount").asLong()).toList();
    }
}
