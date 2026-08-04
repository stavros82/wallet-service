package com.example.wallet.service;

import com.example.wallet.dto.WalletOperationResponseDto;
import com.example.wallet.exception.CurrencyMismatchException;
import com.example.wallet.exception.InsufficientFundsException;
import com.example.wallet.mapper.WalletMapper;
import com.example.wallet.model.LedgerEntryType;
import com.example.wallet.model.Wallet;
import com.example.wallet.model.WalletLedger;
import com.example.wallet.repository.WalletLedgerRepository;
import com.example.wallet.repository.WalletRepository;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * Manages wallet balance updates and immutable ledger entries.
 *
 * Responsibilities:
 * 1. Pessimistic lock on wallet row (SELECT FOR UPDATE)
 * 2. Validate currency matches
 * 3. Prevent negative balances
 * 4. Update wallet balance
 * 5. Append ledger entry (never updated/deleted)
 * 6. Handle race conditions via unique constraint on transaction_id
 */
@Service
public class WalletLedgerService {

    private static final Logger logger = LoggerFactory.getLogger(WalletLedgerService.class);

    private final WalletRepository walletRepository;
    private final WalletLedgerRepository walletLedgerRepository;

    public WalletLedgerService(WalletRepository walletRepository,
                               WalletLedgerRepository walletLedgerRepository) {
        this.walletRepository = walletRepository;
        this.walletLedgerRepository = walletLedgerRepository;
    }

    /**
     * Apply transaction and record in immutable ledger.
     * Protected by pessimistic lock on wallet row.
     *
     * @throws CurrencyMismatchException if currency doesn't match
     * @throws InsufficientFundsException if debit would result in negative balance
     * @throws EntityNotFoundException if wallet doesn't exist
     */
    public WalletOperationResponseDto applyAndRecord(String transactionId,
                                                     Long playerId,
                                                     String currency,
                                                     Long amount,
                                                     String providerId,
                                                     LedgerEntryType entryType) {
        logger.debug("Applying transaction: transactionId={}, playerId={}, amount={}, type={}",
                transactionId, playerId, amount, entryType);

        // Pessimistic lock ensures no concurrent balance updates
        Wallet wallet = walletRepository.findByPlayerIdForUpdate(playerId)
                .orElseThrow(() -> {
                    logger.error("Wallet not found for playerId={}", playerId);
                    return new EntityNotFoundException("Wallet not found for playerId=" + playerId);
                });

        // Validate currency
        String walletCurrency = wallet.getCurrency();
        if (!walletCurrency.equalsIgnoreCase(currency)) {
            logger.warn("Currency mismatch: playerId={}, wallet currency={}, requested={}",
                    playerId, walletCurrency, currency);
            throw new CurrencyMismatchException(playerId, walletCurrency, currency);
        }

        // Calculate new balance
        long balanceBefore = wallet.getBalance();
        long delta = WalletMapper.toDelta(entryType, amount);
        long balanceAfter = balanceBefore + delta;

        // Prevent negative balance
        if (balanceAfter < 0) {
            logger.warn("Insufficient funds: playerId={}, balanceBefore={}, requested debit={}",
                    playerId, balanceBefore, amount);
            throw new InsufficientFundsException(playerId, balanceBefore, amount);
        }

        // Update wallet balance
        wallet.setBalance(balanceAfter);
        wallet.setUpdatedAt(LocalDateTime.now());
        walletRepository.save(wallet);

        logger.debug("Wallet balance updated: playerId={}, before={}, after={}", playerId, balanceBefore, balanceAfter);

        // Create immutable ledger entry
        WalletLedger ledger = new WalletLedger();
        ledger.setTransactionId(transactionId);
        ledger.setPlayerId(playerId);
        ledger.setCurrency(currency.toUpperCase());
        ledger.setEntryType(entryType);
        ledger.setAmount(amount);
        ledger.setDelta(delta);
        ledger.setBalanceBefore(balanceBefore);
        ledger.setBalanceAfter(balanceAfter);
        ledger.setProviderId(providerId);
        ledger.setCreatedAt(LocalDateTime.now());

        // Save ledger entry with duplicate detection via unique constraint
        try {
            walletLedgerRepository.save(ledger);
            logger.info("Ledger entry created: transactionId={}, playerId={}, delta={}",
                    transactionId, playerId, delta);
        } catch (DataIntegrityViolationException e) {
            // Unique constraint violation - this is a duplicate transaction
            logger.info("Duplicate transaction detected (unique constraint violation): transactionId={}, playerId={}",
                    transactionId, playerId);
            return walletLedgerRepository.findByTransactionId(transactionId)
                    .map(dup -> {
                        logger.debug("Returning cached response for duplicate: transactionId={}", transactionId);
                        return WalletMapper.toOperationResponse(dup, true);
                    })
                    .orElseThrow(() -> {
                        logger.error("Duplicate constraint violated but ledger entry not found: transactionId={}",
                                transactionId, e);
                        return e;
                    });
        }

        return WalletMapper.toOperationResponse(ledger, false);
    }
}
