package com.fintech.marketplace.order;

import com.fintech.marketplace.common.Headers;
import com.fintech.marketplace.common.ServiceTokenFeignConfiguration;
import java.util.UUID;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = ProcessingClient.DEPENDENCY, url = "${processing-service.url}",
        configuration = ServiceTokenFeignConfiguration.class)
interface ProcessingApi {

    @PostMapping("/v1/payments")
    Payment createPayment(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader(Headers.ACTOR_ID) String actorId,
            @RequestBody CreatePaymentBody body);

    @GetMapping("/v1/payments/{id}")
    Payment getPayment(@PathVariable("id") UUID id);

    @PostMapping("/v1/payments/{id}/refunds")
    Refund createRefund(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader(Headers.ACTOR_ID) String actorId,
            @PathVariable("id") UUID paymentId,
            @RequestBody CreateRefundBody body);

    @GetMapping("/v1/refunds/{id}")
    Refund getRefund(@PathVariable("id") UUID id);

    record CreatePaymentBody(UUID payerAccountId, UUID payeeAccountId, long amount, String currency) {
    }

    record CreateRefundBody(long amount) {
    }
}
