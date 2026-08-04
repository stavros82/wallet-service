package com.example.wallet.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record WalletOperationRequestDto(
        @NotNull Long playerId,
        @NotBlank String transactionId,
        @NotBlank @Size(min = 3, max = 3) String currency,
        @NotNull @Positive Long amount,
        String providerId
) {
}
