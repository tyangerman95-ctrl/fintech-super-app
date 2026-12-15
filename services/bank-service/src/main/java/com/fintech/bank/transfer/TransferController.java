package com.fintech.bank.transfer;

import com.fintech.bank.client.Client;
import com.fintech.bank.client.ClientService;
import com.fintech.bank.common.Audit;
import com.fintech.bank.common.IdempotencyKeys;
import com.fintech.idempotency.IdempotentExecutor;
import jakarta.validation.Valid;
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
@RequestMapping("/v1/transfers")
class TransferController {

    private final ClientService clients;
    private final TransferService transfers;
    private final IdempotentExecutor idempotent;

    TransferController(ClientService clients, TransferService transfers, IdempotentExecutor idempotent) {
        this.clients = clients;
        this.transfers = transfers;
        this.idempotent = idempotent;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    TransferResponse transferByPhone(@AuthenticationPrincipal Jwt jwt,
            @RequestHeader(IdempotentExecutor.HEADER) String idempotencyKey,
            @Valid @RequestBody CreateTransferRequest request) {
        String userId = jwt.getSubject();
        String scopedKey = IdempotencyKeys.scoped(userId, idempotencyKey);
        Client sender = clients.require(userId);
        return idempotent.executeOutsideTransaction(scopedKey, request, TransferResponse.class,
                () -> transfers.transferByPhone(sender, request, scopedKey, new Audit(idempotencyKey, userId)));
    }

    @GetMapping("/{id}")
    TransferResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return transfers.get(clients.require(jwt.getSubject()), id);
    }
}
