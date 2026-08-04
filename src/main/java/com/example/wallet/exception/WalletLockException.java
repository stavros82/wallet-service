package com.example.wallet.exception;

/**
 * Thrown when Redis distributed lock cannot be acquired within timeout.
 * Indicates high contention or stale locks on player's wallet.
 */
public class WalletLockException extends WalletServiceException {

    public WalletLockException(Long playerId, long timeoutMs) {
        super("WALLET_LOCKED",
                String.format("Wallet is busy for playerId=%d. Lock timeout after %dms. " +
                        "This may indicate high concurrent load or stale lock. Retry after a brief delay.",
                        playerId, timeoutMs));
    }

    public WalletLockException(Long playerId, long timeoutMs, Throwable cause) {
        super("WALLET_LOCKED",
                String.format("Wallet is busy for playerId=%d. Lock timeout after %dms",
                        playerId, timeoutMs),
                cause);
    }
}
