package com.fintech.bank.transfer;

import com.fintech.bank.client.Phones;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.util.UUID;

public record CreateTransferRequest(
        @NotNull UUID fromAccountId,
        @NotBlank @Pattern(regexp = Phones.PATTERN, message = Phones.MESSAGE) String phone,
        @Positive @Max(100_000_000) long amount) {
}
