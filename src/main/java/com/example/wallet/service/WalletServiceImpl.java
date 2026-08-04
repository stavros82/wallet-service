package com.example.wallet.service;

import com.example.wallet.dto.GetBalanceResponseDto;
import com.example.wallet.dto.WalletOperationResponseDto;
import com.example.wallet.model.LedgerEntryType;

import org.springframework.stereotype.Service;

@Service
public class WalletServiceImpl implements WalletService {

    private final WalletTransactionProcessor walletTransactionProcessor;

    public WalletServiceImpl(WalletTransactionProcessor walletTransactionProcessor) {
        this.walletTransactionProcessor = walletTransactionProcessor;
    }

    @Override
    public WalletOperationResponseDto debit(String transactionId,
                                            Long playerId,
                                            String currency,
                                            Long amount,
                                            String providerId) {
        return walletTransactionProcessor.process(
                transactionId, playerId, currency, amount, providerId, LedgerEntryType.DEBIT
        );
    }

    @Override
    public WalletOperationResponseDto credit(String transactionId,
                                             Long playerId,
                                             String currency,
                                             Long amount,
                                             String providerId) {
        return walletTransactionProcessor.process(
                transactionId, playerId, currency, amount, providerId, LedgerEntryType.CREDIT
        );
    }

    @Override
    public GetBalanceResponseDto getBalance(Long playerId) {
        return walletTransactionProcessor.getBalance(playerId);
    }
}
