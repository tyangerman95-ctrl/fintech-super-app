package com.fintech.assistant.bank;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = BankClient.SERVICE, url = "${bank-service.url}")
interface BankApi {

    @GetMapping("/v1/accounts")
    List<BankAccount> accounts(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization);

    @GetMapping("/v1/accounts/{id}/statement")
    Statement statement(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            @PathVariable("id") UUID accountId,
            @RequestParam("limit") int limit);

    @GetMapping("/v1/accounts/{id}/statement/summary")
    StatementSummary summary(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            @PathVariable("id") UUID accountId,
            @RequestParam("from") Instant from,
            @RequestParam("to") Instant to,
            @RequestParam("counterparties") int counterparties);

    record Statement(List<StatementLine> lines) {
    }
}
