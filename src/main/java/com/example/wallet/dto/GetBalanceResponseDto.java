package com.example.wallet.dto;

public record GetBalanceResponseDto(
        Long playerId,
        String currency,
        Long balance
) {
}
