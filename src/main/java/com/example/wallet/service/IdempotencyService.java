package com.example.wallet.service;

import com.example.wallet.dto.WalletOperationResponseDto;
import com.example.wallet.mapper.WalletMapper;
import com.example.wallet.repository.WalletLedgerRepository;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class IdempotencyService {

    private final WalletLedgerRepository walletLedgerRepository;

    public IdempotencyService(WalletLedgerRepository walletLedgerRepository) {
        this.walletLedgerRepository = walletLedgerRepository;
    }

    public Optional<WalletOperationResponseDto> findDuplicate(String transactionId) {
        return walletLedgerRepository.findByTransactionId(transactionId)
                .map(existing -> WalletMapper.toOperationResponse(existing, true));
    }
}
