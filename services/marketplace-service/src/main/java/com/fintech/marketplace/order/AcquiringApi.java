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

@FeignClient(name = AcquiringClient.DEPENDENCY, url = "${acquiring-sim.url}",
        configuration = ServiceTokenFeignConfiguration.class)
interface AcquiringApi {

    @PostMapping("/v1/card-payments")
    CardPayment charge(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader(Headers.ACTOR_ID) String actorId,
            @RequestBody ChargeBody body);

    @GetMapping("/v1/card-payments/{id}")
    CardPayment get(@PathVariable("id") UUID id);

    @PostMapping("/v1/card-payments/{id}/refunds")
    CardRefund refund(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader(Headers.ACTOR_ID) String actorId,
            @PathVariable("id") UUID cardPaymentId,
            @RequestBody RefundBody body);

    record ChargeBody(String cardToken, long amount, String currency, String merchantReference) {
    }

    record RefundBody(long amount) {
    }
}
