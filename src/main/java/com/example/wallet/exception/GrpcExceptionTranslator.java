package com.example.wallet.exception;

import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/**
 * Translates Java exceptions to gRPC status codes.
 * Ensures consistent error responses across all gRPC endpoints.
 *
 * Mapping:
 *   - EntityNotFoundException        → NOT_FOUND (404)
 *   - CurrencyMismatchException      → INVALID_ARGUMENT (400)
 *   - InsufficientFundsException     → FAILED_PRECONDITION (400)
 *   - WalletLockException            → UNAVAILABLE (503)
 *   - DataIntegrityViolationException → ALREADY_EXISTS (409)
 *   - WalletServiceException         → INTERNAL (500)
 *   - All others                     → INTERNAL (500)
 */
@Component
public class GrpcExceptionTranslator {

    private static final Logger logger = LoggerFactory.getLogger(GrpcExceptionTranslator.class);

    public StatusRuntimeException toStatusRuntimeException(Throwable throwable) {
        logger.debug("Translating exception to gRPC status", throwable);

        // Custom wallet exceptions with specific error codes
        if (throwable instanceof CurrencyMismatchException e) {
            return buildStatusException(Status.INVALID_ARGUMENT, e.getErrorCode(), e.getMessage());
        }

        if (throwable instanceof InsufficientFundsException e) {
            return buildStatusException(Status.FAILED_PRECONDITION, e.getErrorCode(), e.getMessage());
        }

        if (throwable instanceof WalletLockException e) {
            return buildStatusException(Status.UNAVAILABLE, e.getErrorCode(), e.getMessage());
        }

        if (throwable instanceof WalletServiceException e) {
            logger.warn("Wallet service error [{}]: {}", e.getErrorCode(), e.getMessage());
            return buildStatusException(Status.INTERNAL, e.getErrorCode(), e.getMessage());
        }

        // Standard exceptions
        if (throwable instanceof EntityNotFoundException) {
            return buildStatusException(Status.NOT_FOUND, "WALLET_NOT_FOUND", throwable.getMessage());
        }

        if (throwable instanceof IllegalArgumentException) {
            return buildStatusException(Status.INVALID_ARGUMENT, "INVALID_ARGUMENT", throwable.getMessage());
        }

        if (throwable instanceof IllegalStateException) {
            return buildStatusException(Status.FAILED_PRECONDITION, "PRECONDITION_FAILED", throwable.getMessage());
        }

        if (throwable instanceof DataIntegrityViolationException) {
            logger.warn("Data integrity violation - likely duplicate transaction_id");
            return buildStatusException(Status.ALREADY_EXISTS, "DUPLICATE_TRANSACTION",
                    "Duplicate or conflicting wallet transaction");
        }

        // Fallback for unexpected errors
        logger.error("Unexpected error encountered", throwable);
        return buildStatusException(Status.INTERNAL, "INTERNAL_ERROR",
                "Unexpected internal error. Please contact support.");
    }

    /**
     * Build a Status exception with error code in description.
     */
    private StatusRuntimeException buildStatusException(Status status, String errorCode, String message) {
        return status
                .withDescription(message)
                .asRuntimeException();
    }
}
