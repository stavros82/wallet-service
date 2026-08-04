package com.example.wallet.exception;

/**
 * Thrown when a wallet operation encounters a currency mismatch.
 * The player's wallet is denominated in one currency but the operation requested a different one.
 */
public class CurrencyMismatchException extends WalletServiceException {

    public CurrencyMismatchException(Long playerId, String walletCurrency, String requestedCurrency) {
        super("CURRENCY_MISMATCH",
                String.format("Currency mismatch for playerId=%d. Wallet currency=%s, requested=%s",
                        playerId, walletCurrency, requestedCurrency));
    }
}
