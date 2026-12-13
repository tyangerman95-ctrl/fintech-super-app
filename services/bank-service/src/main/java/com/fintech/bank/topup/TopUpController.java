package com.fintech.bank.topup;

import com.fintech.bank.client.Client;
import com.fintech.bank.client.ClientService;
import com.fintech.bank.common.Audit;
import com.fintech.bank.common.IdempotencyKeys;
import com.fintech.idempotency.IdempotentExecutor;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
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
@ConditionalOnBooleanProperty("bank.simulated-top-up.enabled")
class TopUpController {

    private final ClientService clients;
    private final TopUpService topUps;
    private final IdempotentExecutor idempotent;

    TopUpController(ClientService clients, TopUpService topUps, IdempotentExecutor idempotent) {
        this.clients = clients;
        this.topUps = topUps;
        this.idempotent = idempotent;
    }

    @PostMapping("/v1/accounts/{accountId}/top-ups")
    @ResponseStatus(HttpStatus.CREATED)
    TopUpResponse topUp(@AuthenticationPrincipal Jwt jwt,
            @RequestHeader(IdempotentExecutor.HEADER) String idempotencyKey,
            @PathVariable UUID accountId,
            @Valid @RequestBody TopUpRequest request) {
        String userId = jwt.getSubject();
        String scopedKey = IdempotencyKeys.scoped(userId, idempotencyKey);
        Client client = clients.require(userId);
        return idempotent.execute(scopedKey, new Command(accountId, request), TopUpResponse.class,
                () -> topUps.topUp(client, accountId, request, scopedKey, new Audit(idempotencyKey, userId)));
    }

    private record Command(UUID accountId, TopUpRequest request) {
    }
}
