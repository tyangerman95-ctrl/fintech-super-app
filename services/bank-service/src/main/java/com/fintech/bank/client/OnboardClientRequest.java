package com.fintech.bank.client;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record OnboardClientRequest(
        @NotBlank @Pattern(regexp = Phones.PATTERN, message = Phones.MESSAGE) String phone,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName) {
}
