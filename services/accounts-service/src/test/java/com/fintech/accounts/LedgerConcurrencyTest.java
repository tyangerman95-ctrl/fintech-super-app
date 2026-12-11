package com.fintech.accounts;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class LedgerConcurrencyTest extends AccountsIntegrationTest {

    @Test
    void parallelTransfersInBothDirectionsKeepBalancesCorrect() throws Exception {
        UUID system = openAccount("SYSTEM");
        UUID alice = openAccount("CUSTOMER");
        UUID bob = openAccount("CUSTOMER");
        transfer(system, alice, 10_000);
        transfer(system, bob, 10_000);

        List<Callable<Integer>> transfers = IntStream.range(0, 100)
                .mapToObj(i -> (Callable<Integer>) () -> i % 2 == 0
                        ? transfer(alice, bob, 10).status()
                        : transfer(bob, alice, 10).status())
                .toList();

        List<Integer> statuses = runInParallel(transfers);

        assertThat(statuses).containsOnly(201);
        assertThat(account(alice).get("balance").asLong()).isEqualTo(10_000);
        assertThat(account(bob).get("balance").asLong()).isEqualTo(10_000);
        assertLedgerIsBalanced();
    }

    @Test
    void parallelHoldsNeverOverdrawAccount() throws Exception {
        UUID account = openFundedAccount(5_000);

        List<Callable<Integer>> holds = IntStream.range(0, 100)
                .mapToObj(i -> (Callable<Integer>) () -> createHold(account, 100).status())
                .toList();

        List<Integer> statuses = runInParallel(holds);

        assertThat(statuses).filteredOn(status -> status == 201).hasSize(50);
        assertThat(statuses).filteredOn(status -> status == 422).hasSize(50);
        assertThat(account(account).get("availableBalance").asLong()).isZero();
        assertThat(account(account).get("heldAmount").asLong()).isEqualTo(5_000);
    }

    @Test
    void parallelSpendingFromOneAccountNeverGoesNegative() throws Exception {
        UUID payer = openFundedAccount(1_000);
        UUID payee = openAccount("CUSTOMER");

        List<Callable<Integer>> transfers = IntStream.range(0, 50)
                .mapToObj(i -> (Callable<Integer>) () -> transfer(payer, payee, 100).status())
                .toList();

        List<Integer> statuses = runInParallel(transfers);

        assertThat(statuses).filteredOn(status -> status == 201).hasSize(10);
        assertThat(account(payer).get("balance").asLong()).isZero();
        assertThat(account(payee).get("balance").asLong()).isEqualTo(1_000);
        assertLedgerIsBalanced();
    }
}
