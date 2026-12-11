package com.fintech.accounts;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class IdempotencyTest extends AccountsIntegrationTest {

    @Test
    void repeatedRequestReturnsSameResultAndPostsOnce() {
        UUID system = openAccount("SYSTEM");
        UUID account = openAccount("CUSTOMER");
        String key = UUID.randomUUID().toString();
        Map<String, Object> body = transferBody(system, account, 500);

        ApiResponse first = post("/v1/ledger-transactions", body, key);
        ApiResponse second = post("/v1/ledger-transactions", body, key);

        assertThat(first.status()).isEqualTo(201);
        assertThat(second.status()).isEqualTo(201);
        assertThat(second.body().get("id")).isEqualTo(first.body().get("id"));
        assertThat(transactionsWithRequestId(key)).isEqualTo(1);
        assertThat(account(account).get("balance").asLong()).isEqualTo(500);
    }

    @Test
    void keyReusedWithDifferentRequestIsRejected() {
        UUID system = openAccount("SYSTEM");
        UUID account = openAccount("CUSTOMER");
        String key = UUID.randomUUID().toString();

        post("/v1/ledger-transactions", transferBody(system, account, 500), key);
        ApiResponse reused = post("/v1/ledger-transactions", transferBody(system, account, 999), key);

        assertThat(reused.status()).isEqualTo(422);
        assertThat(account(account).get("balance").asLong()).isEqualTo(500);
    }

    @Test
    void requestWithoutKeyIsRejected() {
        ApiResponse response = post("/v1/accounts", Map.of("type", "CUSTOMER", "currency", CURRENCY), null);

        assertThat(response.status()).isEqualTo(400);
    }

    @Test
    void parallelRequestsWithSameKeyPostOnce() throws Exception {
        UUID system = openAccount("SYSTEM");
        UUID account = openAccount("CUSTOMER");
        String key = UUID.randomUUID().toString();
        Map<String, Object> body = transferBody(system, account, 700);

        List<Callable<Integer>> requests = IntStream.range(0, 20)
                .mapToObj(i -> (Callable<Integer>) () -> post("/v1/ledger-transactions", body, key).status())
                .toList();

        List<Integer> statuses = runInParallel(requests);

        assertThat(statuses).contains(201).allMatch(status -> status == 201 || status == 409);
        assertThat(transactionsWithRequestId(key)).isEqualTo(1);
        assertThat(account(account).get("balance").asLong()).isEqualTo(700);
    }

    @Test
    void failedRequestCanBeRetriedWithSameKey() {
        UUID system = openAccount("SYSTEM");
        UUID payer = openAccount("CUSTOMER");
        UUID payee = openAccount("CUSTOMER");
        String key = UUID.randomUUID().toString();
        Map<String, Object> body = transferBody(payer, payee, 300);

        assertThat(post("/v1/ledger-transactions", body, key).status()).isEqualTo(422);

        transfer(system, payer, 300);
        assertThat(post("/v1/ledger-transactions", body, key).status()).isEqualTo(201);
        assertThat(account(payee).get("balance").asLong()).isEqualTo(300);
    }

    private Map<String, Object> transferBody(UUID debit, UUID credit, long amount) {
        return Map.of("debitAccountId", debit, "creditAccountId", credit, "amount", amount, "currency", CURRENCY);
    }

    private int transactionsWithRequestId(String key) {
        return jdbc.sql("SELECT count(*) FROM ledger_transactions WHERE request_id = :key")
                .param("key", key)
                .query(Integer.class)
                .single();
    }
}
