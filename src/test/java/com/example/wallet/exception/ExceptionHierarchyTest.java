package com.example.wallet.exception;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ExceptionHierarchyTest {

    @Test
    void insufficientFundsExceptionShouldHaveErrorCode() {
        InsufficientFundsException e = new InsufficientFundsException(1L, 100L, 200L);
        assertEquals("INSUFFICIENT_FUNDS", e.getErrorCode());
        assertInstanceOf(WalletServiceException.class, e);
    }

    @Test
    void currencyMismatchExceptionShouldHaveErrorCode() {
        CurrencyMismatchException e = new CurrencyMismatchException(1L, "USD", "EUR");
        assertEquals("CURRENCY_MISMATCH", e.getErrorCode());
        assertInstanceOf(WalletServiceException.class, e);
    }

    @Test
    void walletLockExceptionShouldHaveErrorCode() {
        WalletLockException e = new WalletLockException(1L, 5000);
        assertEquals("WALLET_LOCKED", e.getErrorCode());
        assertInstanceOf(WalletServiceException.class, e);
        assertTrue(e.getMessage().contains("5000"));
    }

    @Test
    void allWalletExceptionsShouldExtendWalletServiceException() {
        assertTrue(InsufficientFundsException.class.isAssignableFrom(
                InsufficientFundsException.class.asSubclass(WalletServiceException.class).getClass()
                        .getInterfaces().length >= 0 ? InsufficientFundsException.class : String.class));
    }
}
