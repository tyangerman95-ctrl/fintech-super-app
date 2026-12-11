package com.fintech.accounts.hold;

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
@RequestMapping("/v1/holds")
public class HoldController {

    private final HoldService holds;
    private final IdempotentExecutor idempotent;

    public HoldController(HoldService holds, IdempotentExecutor idempotent) {
        this.holds = holds;
        this.idempotent = idempotent;
    }

    @PostMapping
    public ResponseEntity<HoldResponse> create(
            @RequestHeader(IdempotentExecutor.HEADER) String idempotencyKey,
            @RequestHeader(Headers.ACTOR_ID) String actorId,
            @Valid @RequestBody CreateHoldRequest request) {
        HoldResponse response = idempotent.execute(idempotencyKey, request, HoldResponse.class,
                () -> holds.create(request, new Audit(idempotencyKey, actorId)));
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/{id}/capture")
    public HoldResponse capture(
            @RequestHeader(IdempotentExecutor.HEADER) String idempotencyKey,
            @RequestHeader(Headers.ACTOR_ID) String actorId,
            @PathVariable UUID id,
            @Valid @RequestBody CaptureHoldRequest request) {
        CaptureHoldCommand command = new CaptureHoldCommand(id, request.creditAccountId());
        return idempotent.execute(idempotencyKey, command, HoldResponse.class,
                () -> holds.capture(command, new Audit(idempotencyKey, actorId)));
    }

    @PostMapping("/{id}/release")
    public HoldResponse release(
            @RequestHeader(IdempotentExecutor.HEADER) String idempotencyKey,
            @RequestHeader(Headers.ACTOR_ID) String actorId,
            @PathVariable UUID id) {
        ReleaseHoldCommand command = new ReleaseHoldCommand(id);
        return idempotent.execute(idempotencyKey, command, HoldResponse.class, () -> holds.release(command));
    }

    @GetMapping("/{id}")
    public HoldResponse get(@PathVariable UUID id) {
        return holds.get(id);
    }
}
