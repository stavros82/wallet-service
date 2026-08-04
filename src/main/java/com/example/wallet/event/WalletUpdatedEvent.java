package com.example.wallet.event;

public record WalletUpdatedEvent(
        String transactionId,
        Long playerId,
        String providerId,
        String currency,
        String entryType,
        Long amount,
        long delta,
        Long balanceBefore,
        Long balanceAfter,
        String createdAt
) {
}
