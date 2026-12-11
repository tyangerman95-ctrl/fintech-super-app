package com.fintech.accounts.account;

import com.fintech.accounts.common.Audit;
import com.fintech.accounts.common.Headers;
import com.fintech.idempotency.IdempotentExecutor;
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
@RequestMapping("/v1/accounts")
public class AccountController {

    private final AccountService accounts;
    private final IdempotentExecutor idempotent;

    public AccountController(AccountService accounts, IdempotentExecutor idempotent) {
        this.accounts = accounts;
        this.idempotent = idempotent;
    }

    @PostMapping
    public ResponseEntity<AccountResponse> open(
            @RequestHeader(IdempotentExecutor.HEADER) String idempotencyKey,
            @RequestHeader(Headers.ACTOR_ID) String actorId,
            @Valid @RequestBody OpenAccountRequest request) {
        AccountResponse response = idempotent.execute(idempotencyKey, request, AccountResponse.class,
                () -> accounts.open(request, new Audit(idempotencyKey, actorId)));
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    public AccountResponse get(@PathVariable UUID id) {
        return accounts.get(id);
    }
}
