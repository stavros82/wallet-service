package com.example.wallet.dto;

public record WalletOperationResponseDto(
        String transactionId,
        Long playerId,
        String currency,
        Long amount,
        Long balanceBefore,
        Long balanceAfter,
        String status,
        boolean duplicate
) {
}
