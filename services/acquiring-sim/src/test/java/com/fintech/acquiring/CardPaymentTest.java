package com.fintech.acquiring;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.fintech.security.test.TestIdentityProvider;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

class CardPaymentTest extends AcquiringIntegrationTest {

    @Test
    void healthIsPublicAndEverythingElseNeedsAMerchantToken() {
        String path = "/v1/card-payments/" + UUID.randomUUID();

        assertThat(get(null, "/actuator/health").text("status")).isEqualTo("UP");
        assertThat(get(null, path).status()).isEqualTo(401);
        assertThat(get(TestIdentityProvider.userToken("user-1", "fintech-api", "marketplace-service"), path).status())
                .isEqualTo(401);
        assertThat(get(MERCHANT_TOKEN, path).status()).isEqualTo(404);
    }

    @Test
    void cardTokenDecidesTheOutcome() {
        ApiResponse captured = charge("tok_success", 5_000);
        ApiResponse noFunds = charge("tok_insufficient_funds", 5_000);
        ApiResponse expired = charge("tok_expired_card", 5_000);

        assertThat(captured.status()).isEqualTo(201);
        assertThat(captured.text("status")).isEqualTo("CAPTURED");
        assertThat(noFunds.status()).isEqualTo(201);
        assertThat(noFunds.text("status")).isEqualTo("DECLINED");
        assertThat(noFunds.text("declineReason")).isEqualTo("Insufficient funds on the card");
        assertThat(expired.text("declineReason")).isEqualTo("The card has expired");
        assertThat(charge("tok_unknown", 5_000).status()).isEqualTo(422);
        assertThat(charge("tok_success", 0).status()).isEqualTo(400);
    }

    @Test
    void delayedPaymentIsCapturedLater() {
        ApiResponse created = charge("tok_delayed", 5_000);
        String path = "/v1/card-payments/" + created.text("id");

        assertThat(created.text("status")).isEqualTo("PROCESSING");
        assertThat(refund(created.text("id"), 5_000).status()).isEqualTo(422);
        await().atMost(Duration.ofSeconds(10))
                .until(() -> get(MERCHANT_TOKEN, path).text("status").equals("CAPTURED"));
    }

    @Test
    void lateAnswerCanBeReadWithTheSameKey() {
        Map<String, Object> request = chargeRequest("tok_timeout", 5_000, UUID.randomUUID().toString());
        String key = UUID.randomUUID().toString();

        Instant started = Instant.now();
        ApiResponse late = post(MERCHANT_TOKEN, "/v1/card-payments", request, key);
        assertThat(Duration.between(started, Instant.now())).isGreaterThan(Duration.ofMillis(1_900));

        Instant repeated = Instant.now();
        ApiResponse repeat = post(MERCHANT_TOKEN, "/v1/card-payments", request, key);
        assertThat(Duration.between(repeated, Instant.now())).isLessThan(Duration.ofMillis(1_500));
        assertThat(repeat.text("id")).isEqualTo(late.text("id"));
        assertThat(repeat.text("status")).isEqualTo("CAPTURED");
    }

    @Test
    void oneMerchantReferenceIsChargedOnceEvenWithAnotherKey() {
        String reference = UUID.randomUUID().toString();

        ApiResponse first = post(MERCHANT_TOKEN, "/v1/card-payments",
                chargeRequest("tok_success", 5_000, reference), UUID.randomUUID().toString());
        ApiResponse second = post(MERCHANT_TOKEN, "/v1/card-payments",
                chargeRequest("tok_success", 5_000, reference), UUID.randomUUID().toString());
        ApiResponse other = post(MERCHANT_TOKEN, "/v1/card-payments",
                chargeRequest("tok_success", 9_000, reference), UUID.randomUUID().toString());

        assertThat(second.text("id")).isEqualTo(first.text("id"));
        assertThat(other.status()).isEqualTo(422);
    }

    @Test
    void merchantsDoNotSeeOrRefundEachOthersPayments() {
        String id = charge("tok_success", 5_000).text("id");

        assertThat(get(OTHER_MERCHANT_TOKEN, "/v1/card-payments/" + id).status()).isEqualTo(404);
        assertThat(refund(OTHER_MERCHANT_TOKEN, id, 5_000, UUID.randomUUID().toString()).status()).isEqualTo(404);
    }

    @Test
    void refundsNeverExceedThePayment() throws Exception {
        String id = charge("tok_success", 5_000).text("id");
        List<Callable<Integer>> refunds = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            refunds.add(() -> refund(id, 1_000).status());
        }

        List<Integer> statuses = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(10)) {
            for (Future<Integer> future : pool.invokeAll(refunds)) {
                statuses.add(future.get());
            }
        }

        assertThat(statuses).filteredOn(status -> status == 201).hasSize(5);
        assertThat(statuses).filteredOn(status -> status == 422).hasSize(5);
        assertThat(get(MERCHANT_TOKEN, "/v1/card-payments/" + id).body().get("refundedAmount").asLong())
                .isEqualTo(5_000);
    }

    @Test
    void repeatedRefundReturnsTheSameRefund() {
        String id = charge("tok_success", 5_000).text("id");
        String key = UUID.randomUUID().toString();

        ApiResponse first = refund(MERCHANT_TOKEN, id, 5_000, key);
        ApiResponse second = refund(MERCHANT_TOKEN, id, 5_000, key);

        assertThat(first.status()).isEqualTo(201);
        assertThat(first.text("status")).isEqualTo("COMPLETED");
        assertThat(second.text("id")).isEqualTo(first.text("id"));
    }
}
