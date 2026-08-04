package com.example.wallet.service;

import com.example.wallet.dto.WalletOperationResponseDto;
import com.example.wallet.model.LedgerEntryType;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class WalletTransactionExecutor {

    private final IdempotencyService idempotencyService;
    private final WalletLedgerService walletLedgerService;

    public WalletTransactionExecutor(IdempotencyService idempotencyService,
                                     WalletLedgerService walletLedgerService) {
        this.idempotencyService = idempotencyService;
        this.walletLedgerService = walletLedgerService;
    }

    @Transactional
    public WalletOperationResponseDto execute(String transactionId,
                                              Long playerId,
                                              String currency,
                                              Long amount,
                                              String providerId,
                                              LedgerEntryType entryType) {
        return idempotencyService.findDuplicate(transactionId)
                .orElseGet(() -> walletLedgerService.applyAndRecord(
                        transactionId, playerId, currency, amount, providerId, entryType));
    }
}
