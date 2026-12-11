package com.fintech.accounts.hold;

import java.util.UUID;

public record ReleaseHoldCommand(UUID holdId) {
}
