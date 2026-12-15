package com.fintech.marketplace.seller;

import com.fintech.marketplace.common.Headers;
import com.fintech.marketplace.common.ServiceTokenFeignConfiguration;
import java.util.UUID;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = AccountsClient.DEPENDENCY, url = "${accounts-service.url}",
        configuration = ServiceTokenFeignConfiguration.class)
interface AccountsApi {

    @PostMapping("/v1/accounts")
    PlatformAccount openAccount(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader(Headers.ACTOR_ID) String actorId,
            @RequestBody OpenAccountBody body);

    @GetMapping("/v1/accounts/{id}")
    PlatformAccount getAccount(@PathVariable("id") UUID id);

    record OpenAccountBody(String type, String currency) {
    }
}
