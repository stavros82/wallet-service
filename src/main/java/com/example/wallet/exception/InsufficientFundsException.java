package com.example.wallet.exception;

/**
 * Thrown when a wallet operation attempts to debit more than available balance.
 */
public class InsufficientFundsException extends WalletServiceException {

    public InsufficientFundsException(Long playerId, Long currentBalance, Long requiredAmount) {
        super("INSUFFICIENT_FUNDS",
                String.format("Insufficient funds for playerId=%d. Current balance=%d, required=%d",
                        playerId, currentBalance, requiredAmount));
    }
}
