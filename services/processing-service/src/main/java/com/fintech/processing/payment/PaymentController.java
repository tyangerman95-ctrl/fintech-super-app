package com.fintech.processing.payment;

import com.fintech.idempotency.IdempotentExecutor;
import com.fintech.processing.common.Audit;
import com.fintech.processing.common.Headers;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/payments")
public class PaymentController {

    private final PaymentService payments;
    private final PaymentSaga saga;
    private final IdempotentExecutor idempotent;

    public PaymentController(PaymentService payments, PaymentSaga saga, IdempotentExecutor idempotent) {
        this.payments = payments;
        this.saga = saga;
        this.idempotent = idempotent;
    }

    @PostMapping
    public ResponseEntity<PaymentResponse> create(
            @RequestHeader(IdempotentExecutor.HEADER) String idempotencyKey,
            @RequestHeader(Headers.ACTOR_ID) String actorId,
            @Valid @RequestBody CreatePaymentRequest request) {
        PaymentResponse created = idempotent.execute(idempotencyKey, request, PaymentResponse.class,
                () -> payments.create(request, new Audit(idempotencyKey, actorId)));
        saga.advance(created.id());
        return ResponseEntity.status(HttpStatus.CREATED).body(payments.get(created.id()));
    }

    @GetMapping("/{id}")
    public PaymentResponse get(@PathVariable UUID id) {
        return payments.get(id);
    }
}
