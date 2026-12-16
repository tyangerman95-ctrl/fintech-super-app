package com.fintech.bank.recipient;

import com.fintech.bank.client.Phones;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.jspecify.annotations.Nullable;

public record FindRecipientRequest(
        @NotBlank @Pattern(regexp = Phones.PATTERN, message = Phones.MESSAGE) String phone,
        @Pattern(regexp = "[A-Z]{3}") @Nullable String currency) {

    String currencyOrDefault() {
        return currency == null ? "KZT" : currency;
    }
}
