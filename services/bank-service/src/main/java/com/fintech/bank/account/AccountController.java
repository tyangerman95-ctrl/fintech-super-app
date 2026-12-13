package com.fintech.bank.account;

import com.fintech.bank.client.Client;
import com.fintech.bank.client.ClientService;
import com.fintech.bank.common.Audit;
import com.fintech.bank.common.IdempotencyKeys;
import com.fintech.idempotency.IdempotentExecutor;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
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
@RequestMapping("/v1/accounts")
class AccountController {

    private final ClientService clients;
    private final AccountService accounts;
    private final IdempotentExecutor idempotent;

    AccountController(ClientService clients, AccountService accounts, IdempotentExecutor idempotent) {
        this.clients = clients;
        this.accounts = accounts;
        this.idempotent = idempotent;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    AccountResponse open(@AuthenticationPrincipal Jwt jwt,
            @RequestHeader(IdempotentExecutor.HEADER) String idempotencyKey,
            @Valid @RequestBody OpenAccountRequest request) {
        String userId = jwt.getSubject();
        String scopedKey = IdempotencyKeys.scoped(userId, idempotencyKey);
        Client client = clients.require(userId);
        return idempotent.execute(scopedKey, request, AccountResponse.class,
                () -> accounts.open(client, request, scopedKey, new Audit(idempotencyKey, userId)));
    }

    @GetMapping
    List<AccountResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return accounts.list(clients.require(jwt.getSubject()));
    }

    @GetMapping("/{id}")
    AccountResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return accounts.get(clients.require(jwt.getSubject()), id);
    }
}
