package com.fintech.accounts.hold;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CaptureHoldRequest(@NotNull UUID creditAccountId) {
}
