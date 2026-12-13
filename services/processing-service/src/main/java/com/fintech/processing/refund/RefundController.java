package com.fintech.processing.refund;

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
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RefundController {

    private final RefundService refunds;
    private final RefundSaga saga;
    private final IdempotentExecutor idempotent;

    RefundController(RefundService refunds, RefundSaga saga, IdempotentExecutor idempotent) {
        this.refunds = refunds;
        this.saga = saga;
        this.idempotent = idempotent;
    }

    @PostMapping("/v1/payments/{paymentId}/refunds")
    public ResponseEntity<RefundResponse> create(
            @RequestHeader(IdempotentExecutor.HEADER) String idempotencyKey,
            @RequestHeader(Headers.ACTOR_ID) String actorId,
            @PathVariable UUID paymentId,
            @Valid @RequestBody CreateRefundRequest request) {
        CreateRefundCommand command = new CreateRefundCommand(paymentId, request.amount());
        RefundResponse created = idempotent.execute(idempotencyKey, command, RefundResponse.class,
                () -> refunds.create(command, new Audit(idempotencyKey, actorId)));
        saga.advance(created.id());
        return ResponseEntity.status(HttpStatus.CREATED).body(refunds.get(created.id()));
    }

    @GetMapping("/v1/refunds/{id}")
    public RefundResponse get(@PathVariable UUID id) {
        return refunds.get(id);
    }
}
