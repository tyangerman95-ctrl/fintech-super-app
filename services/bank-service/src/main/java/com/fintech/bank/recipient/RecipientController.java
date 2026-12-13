package com.fintech.bank.recipient;

import com.fintech.bank.client.Client;
import com.fintech.bank.client.ClientService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class RecipientController {

    private final ClientService clients;
    private final Recipients recipients;

    RecipientController(ClientService clients, Recipients recipients) {
        this.clients = clients;
        this.recipients = recipients;
    }

    @PostMapping("/v1/recipients/search")
    RecipientResponse find(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody FindRecipientRequest request) {
        clients.require(jwt.getSubject());
        Client recipient = recipients.find(request.phone(), request.currencyOrDefault()).client();
        return new RecipientResponse(recipient.phone(), recipient.displayName());
    }
}
