package com.fintech.accounts.hold;

import java.util.UUID;

public record CaptureHoldCommand(UUID holdId, UUID creditAccountId) {
}
