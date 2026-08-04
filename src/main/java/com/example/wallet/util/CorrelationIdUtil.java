package com.example.wallet.util;

import org.slf4j.MDC;
import java.util.UUID;

/**
 * Utility for managing MDC (Mapped Diagnostic Context) correlation IDs.
 * All log entries within a request's scope will include the correlation ID,
 * enabling end-to-end tracing across service boundaries.
 */
public class CorrelationIdUtil {

    private static final String CORRELATION_ID_KEY = "correlationId";
    private static final String TRANSACTION_ID_KEY = "transactionId";
    private static final String PLAYER_ID_KEY = "playerId";

    /**
     * Set or get the correlation ID for the current thread.
     * If not set, generates a new UUID.
     */
    public static String getOrCreateCorrelationId() {
        String correlationId = MDC.get(CORRELATION_ID_KEY);
        if (correlationId == null) {
            correlationId = UUID.randomUUID().toString();
            MDC.put(CORRELATION_ID_KEY, correlationId);
        }
        return correlationId;
    }

    /**
     * Set the correlation ID explicitly.
     */
    public static void setCorrelationId(String correlationId) {
        MDC.put(CORRELATION_ID_KEY, correlationId);
    }

    /**
     * Set the transaction ID for the current operation.
     */
    public static void setTransactionId(String transactionId) {
        MDC.put(TRANSACTION_ID_KEY, transactionId);
    }

    /**
     * Set the player ID for the current operation.
     */
    public static void setPlayerId(Long playerId) {
        MDC.put(PLAYER_ID_KEY, playerId != null ? playerId.toString() : null);
    }

    /**
     * Clear all wallet-related MDC entries.
     */
    public static void clearWalletContext() {
        MDC.remove(TRANSACTION_ID_KEY);
        MDC.remove(PLAYER_ID_KEY);
    }

    /**
     * Clear all MDC entries.
     */
    public static void clear() {
        MDC.clear();
    }
}
