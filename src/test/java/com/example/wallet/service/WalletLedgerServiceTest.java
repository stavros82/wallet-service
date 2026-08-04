package com.example.wallet.service;

import com.example.wallet.dto.WalletOperationResponseDto;
import com.example.wallet.exception.CurrencyMismatchException;
import com.example.wallet.exception.InsufficientFundsException;
import com.example.wallet.model.LedgerEntryType;
import com.example.wallet.model.Wallet;
import com.example.wallet.model.WalletLedger;
import com.example.wallet.repository.WalletLedgerRepository;
import com.example.wallet.repository.WalletRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@DisplayName("WalletLedgerService Unit Tests")
class WalletLedgerServiceTest {

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private WalletLedgerRepository walletLedgerRepository;

    private WalletLedgerService service;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new WalletLedgerService(walletRepository, walletLedgerRepository);
    }

    @Test
    @DisplayName("Should throw EntityNotFoundException when wallet not found")
    void shouldThrowEntityNotFoundExceptionWhenWalletNotFound() {
        when(walletRepository.findByPlayerIdForUpdate(anyLong())).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> {
            service.applyAndRecord("txn-001", 1L, "USD", 100L, "provider", LedgerEntryType.DEBIT);
        });
    }

    @Test
    @DisplayName("Should throw CurrencyMismatchException when currency doesn't match")
    void shouldThrowCurrencyMismatchException() {
        Wallet wallet = new Wallet(1L, "USD", 10000L, 0L, LocalDateTime.now());
        when(walletRepository.findByPlayerIdForUpdate(1L)).thenReturn(Optional.of(wallet));

        assertThrows(CurrencyMismatchException.class, () -> {
            service.applyAndRecord("txn-001", 1L, "EUR", 100L, "provider", LedgerEntryType.DEBIT);
        });
    }

    @Test
    @DisplayName("Should throw InsufficientFundsException when balance would be negative")
    void shouldThrowInsufficientFundsException() {
        Wallet wallet = new Wallet(1L, "USD", 100L, 0L, LocalDateTime.now());
        when(walletRepository.findByPlayerIdForUpdate(1L)).thenReturn(Optional.of(wallet));

        assertThrows(InsufficientFundsException.class, () -> {
            service.applyAndRecord("txn-001", 1L, "USD", 200L, "provider", LedgerEntryType.DEBIT);
        });
    }

    @Test
    @DisplayName("Should successfully credit wallet when all validations pass")
    void shouldSuccessfullyCreditWallet() {
        Wallet wallet = new Wallet(1L, "USD", 10000L, 0L, LocalDateTime.now());
        when(walletRepository.findByPlayerIdForUpdate(1L)).thenReturn(Optional.of(wallet));

        WalletLedger expectedLedger = new WalletLedger();
        expectedLedger.setTransactionId("txn-001");
        expectedLedger.setPlayerId(1L);
        expectedLedger.setDelta(500L);
        expectedLedger.setBalanceBefore(10000L);
        expectedLedger.setBalanceAfter(10500L);

        when(walletLedgerRepository.save(any(WalletLedger.class))).thenReturn(expectedLedger);

        WalletOperationResponseDto result = service.applyAndRecord(
                "txn-001", 1L, "USD", 500L, "provider", LedgerEntryType.CREDIT);

        assertNotNull(result);
        assertFalse(result.duplicate());
        assertEquals(10000L, result.balanceBefore());
        assertEquals(10500L, result.balanceAfter());
        assertEquals("SUCCESS", result.status());
    }

    @Test
    @DisplayName("Should successfully debit wallet when sufficient funds")
    void shouldSuccessfullyDebitWallet() {
        Wallet wallet = new Wallet(1L, "USD", 10000L, 0L, LocalDateTime.now());
        when(walletRepository.findByPlayerIdForUpdate(1L)).thenReturn(Optional.of(wallet));

        WalletLedger expectedLedger = new WalletLedger();
        expectedLedger.setTransactionId("txn-001");
        expectedLedger.setPlayerId(1L);
        expectedLedger.setDelta(-500L);
        expectedLedger.setBalanceBefore(10000L);
        expectedLedger.setBalanceAfter(9500L);

        when(walletLedgerRepository.save(any(WalletLedger.class))).thenReturn(expectedLedger);

        WalletOperationResponseDto result = service.applyAndRecord(
                "txn-001", 1L, "USD", 500L, "provider", LedgerEntryType.DEBIT);

        assertNotNull(result);
        assertFalse(result.duplicate());
        assertEquals(10000L, result.balanceBefore());
        assertEquals(9500L, result.balanceAfter());
    }

    @Test
    @DisplayName("Should handle duplicate transaction by returning cached response")
    void shouldHandleDuplicateTransaction() {
        Wallet wallet = new Wallet(1L, "USD", 10000L, 0L, LocalDateTime.now());
        when(walletRepository.findByPlayerIdForUpdate(1L)).thenReturn(Optional.of(wallet));

        WalletLedger existingLedger = new WalletLedger();
        existingLedger.setTransactionId("txn-001");
        existingLedger.setBalanceBefore(10000L);
        existingLedger.setBalanceAfter(9500L);

        when(walletLedgerRepository.save(any(WalletLedger.class)))
                .thenThrow(new DataIntegrityViolationException("Duplicate key"));

        when(walletLedgerRepository.findByTransactionId("txn-001"))
                .thenReturn(Optional.of(existingLedger));

        WalletOperationResponseDto result = service.applyAndRecord(
                "txn-001", 1L, "USD", 500L, "provider", LedgerEntryType.DEBIT);

        assertNotNull(result);
        assertTrue(result.duplicate(), "Should mark as duplicate");
    }

    @Test
    @DisplayName("Should preserve exact balance after credit-debit sequence")
    void shouldPreserveBalanceAfterSequence() {
        Wallet wallet = new Wallet(1L, "USD", 10000L, 0L, LocalDateTime.now());
        when(walletRepository.findByPlayerIdForUpdate(1L)).thenReturn(Optional.of(wallet));

        WalletLedger creditLedger = new WalletLedger();
        creditLedger.setDelta(500L);
        creditLedger.setBalanceBefore(10000L);
        creditLedger.setBalanceAfter(10500L);

        when(walletLedgerRepository.save(any(WalletLedger.class))).thenReturn(creditLedger);

        service.applyAndRecord("txn-001", 1L, "USD", 500L, "provider", LedgerEntryType.CREDIT);

        // After credit: balance = 10500
        wallet.setBalance(10500L);

        WalletLedger debitLedger = new WalletLedger();
        debitLedger.setDelta(-500L);
        debitLedger.setBalanceBefore(10500L);
        debitLedger.setBalanceAfter(10000L);

        when(walletLedgerRepository.save(any(WalletLedger.class))).thenReturn(debitLedger);

        WalletOperationResponseDto result = service.applyAndRecord(
                "txn-002", 1L, "USD", 500L, "provider", LedgerEntryType.DEBIT);

        assertEquals(10000L, result.balanceAfter(), "Balance should return to original");
    }
}
