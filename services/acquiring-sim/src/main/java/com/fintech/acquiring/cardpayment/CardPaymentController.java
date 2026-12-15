package com.fintech.acquiring.cardpayment;

import com.fintech.acquiring.common.Audit;
import com.fintech.acquiring.common.Headers;
import com.fintech.acquiring.common.IdempotencyKeys;
import com.fintech.acquiring.common.Merchants;
import com.fintech.idempotency.IdempotentExecutor;
import jakarta.validation.Valid;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/card-payments")
class CardPaymentController {

    private final CardPaymentService payments;
    private final ResponseDelay responseDelay;
    private final IdempotentExecutor idempotent;

    CardPaymentController(CardPaymentService payments, ResponseDelay responseDelay, IdempotentExecutor idempotent) {
        this.payments = payments;
        this.responseDelay = responseDelay;
        this.idempotent = idempotent;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    CardPaymentResponse charge(@AuthenticationPrincipal Jwt jwt,
            @RequestHeader(IdempotentExecutor.HEADER) String idempotencyKey,
            @RequestHeader(Headers.ACTOR_ID) String actorId,
            @Valid @RequestBody CreateCardPaymentRequest request) {
        String merchantId = Merchants.merchantOf(jwt);
        AtomicBoolean firstAttempt = new AtomicBoolean();
        CardPaymentResponse response = idempotent.execute(IdempotencyKeys.scoped(merchantId, idempotencyKey), request,
                CardPaymentResponse.class, () -> {
                    firstAttempt.set(true);
                    return payments.charge(merchantId, request, new Audit(idempotencyKey, actorId));
                });
        if (firstAttempt.get()) {
            responseDelay.apply(request.cardToken());
        }
        return response;
    }

    @GetMapping("/{id}")
    CardPaymentResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return payments.get(Merchants.merchantOf(jwt), id);
    }
}
