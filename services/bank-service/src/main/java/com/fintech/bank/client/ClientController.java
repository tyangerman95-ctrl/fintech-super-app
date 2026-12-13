package com.fintech.bank.client;

import com.fintech.bank.common.Audit;
import com.fintech.bank.common.IdempotencyKeys;
import com.fintech.idempotency.IdempotentExecutor;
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
@RequestMapping("/v1/clients")
class ClientController {

    private final ClientService clients;
    private final IdempotentExecutor idempotent;

    ClientController(ClientService clients, IdempotentExecutor idempotent) {
        this.clients = clients;
        this.idempotent = idempotent;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ClientResponse onboard(@AuthenticationPrincipal Jwt jwt,
            @RequestHeader(IdempotentExecutor.HEADER) String idempotencyKey,
            @Valid @RequestBody OnboardClientRequest request) {
        String userId = jwt.getSubject();
        return idempotent.execute(IdempotencyKeys.scoped(userId, idempotencyKey), request, ClientResponse.class,
                () -> clients.onboard(userId, request, new Audit(idempotencyKey, userId)));
    }

    @GetMapping("/me")
    ClientResponse current(@AuthenticationPrincipal Jwt jwt) {
        return clients.current(jwt.getSubject());
    }
}
