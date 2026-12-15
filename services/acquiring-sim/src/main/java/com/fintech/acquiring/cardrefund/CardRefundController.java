package com.fintech.acquiring.cardrefund;

import com.fintech.acquiring.common.Audit;
import com.fintech.acquiring.common.Headers;
import com.fintech.acquiring.common.IdempotencyKeys;
import com.fintech.acquiring.common.Merchants;
import com.fintech.idempotency.IdempotentExecutor;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CardRefundController {

    private final CardRefundService refunds;
    private final IdempotentExecutor idempotent;

    CardRefundController(CardRefundService refunds, IdempotentExecutor idempotent) {
        this.refunds = refunds;
        this.idempotent = idempotent;
    }

    @PostMapping("/v1/card-payments/{cardPaymentId}/refunds")
    @ResponseStatus(HttpStatus.CREATED)
    CardRefundResponse refund(@AuthenticationPrincipal Jwt jwt,
            @RequestHeader(IdempotentExecutor.HEADER) String idempotencyKey,
            @RequestHeader(Headers.ACTOR_ID) String actorId,
            @PathVariable UUID cardPaymentId,
            @Valid @RequestBody CreateCardRefundRequest request) {
        String merchantId = Merchants.merchantOf(jwt);
        CreateCardRefundCommand command = new CreateCardRefundCommand(cardPaymentId, request.amount());
        return idempotent.execute(IdempotencyKeys.scoped(merchantId, idempotencyKey), command,
                CardRefundResponse.class,
                () -> refunds.refund(merchantId, command, new Audit(idempotencyKey, actorId)));
    }
}
