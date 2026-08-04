package com.example.wallet.exception;

/**
 * Base exception for wallet service operations.
 * All wallet-specific errors extend this to enable consistent error handling.
 */
public class WalletServiceException extends RuntimeException {

    private final String errorCode;

    public WalletServiceException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public WalletServiceException(String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
