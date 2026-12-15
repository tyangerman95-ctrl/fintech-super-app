package com.fintech.marketplace.seller;

import com.fintech.idempotency.IdempotentExecutor;
import com.fintech.marketplace.common.Audit;
import com.fintech.marketplace.common.IdempotencyKeys;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/sellers")
class SellerController {

    private final SellerService sellers;
    private final IdempotentExecutor idempotent;

    SellerController(SellerService sellers, IdempotentExecutor idempotent) {
        this.sellers = sellers;
        this.idempotent = idempotent;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    SellerResponse register(@AuthenticationPrincipal Jwt jwt,
            @RequestHeader(IdempotentExecutor.HEADER) String idempotencyKey,
            @Valid @RequestBody RegisterSellerRequest request) {
        String userId = jwt.getSubject();
        return idempotent.executeOutsideTransaction(IdempotencyKeys.scoped(userId, idempotencyKey), request,
                SellerResponse.class, () -> sellers.register(userId, request, new Audit(idempotencyKey, userId)));
    }

    @GetMapping("/me")
    SellerResponse me(@AuthenticationPrincipal Jwt jwt) {
        return SellerResponse.from(sellers.requireByUser(jwt.getSubject()));
    }
}
