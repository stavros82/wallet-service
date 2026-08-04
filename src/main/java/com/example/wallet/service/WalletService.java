package com.example.wallet.service;

import com.example.wallet.dto.GetBalanceResponseDto;
import com.example.wallet.dto.WalletOperationResponseDto;

public interface WalletService {

    WalletOperationResponseDto debit(String transactionId,
                                     Long playerId,
                                     String currency,
                                     Long amount,
                                     String providerId);

    WalletOperationResponseDto credit(String transactionId,
                                      Long playerId,
                                      String currency,
                                      Long amount,
                                      String providerId);

    GetBalanceResponseDto getBalance(Long playerId);
}
