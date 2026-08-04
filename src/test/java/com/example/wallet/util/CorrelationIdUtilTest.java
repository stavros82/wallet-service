package com.example.wallet.util;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.slf4j.MDC;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CorrelationIdUtil Tests")
class CorrelationIdUtilTest {

    @BeforeEach
    void setUp() {
        CorrelationIdUtil.clear();
    }

    @Test
    @DisplayName("Should generate UUID if correlation ID not set")
    void shouldGenerateCorrelationIdIfNotSet() {
        String id = CorrelationIdUtil.getOrCreateCorrelationId();

        assertNotNull(id);
        assertFalse(id.isEmpty());
        assertTrue(id.contains("-"), "Should be UUID format");
    }

    @Test
    @DisplayName("Should return same correlation ID on multiple calls")
    void shouldReturnSameIdOnMultipleCalls() {
        String first = CorrelationIdUtil.getOrCreateCorrelationId();
        String second = CorrelationIdUtil.getOrCreateCorrelationId();

        assertEquals(first, second);
    }

    @Test
    @DisplayName("Should set correlation ID explicitly")
    void shouldSetCorrelationIdExplicitly() {
        String customId = "custom-id-123";
        CorrelationIdUtil.setCorrelationId(customId);

        String retrieved = CorrelationIdUtil.getOrCreateCorrelationId();
        assertEquals(customId, retrieved);
    }

    @Test
    @DisplayName("Should set transaction ID in MDC")
    void shouldSetTransactionId() {
        CorrelationIdUtil.setTransactionId("txn-001");
        String txnId = MDC.get("transactionId");

        assertEquals("txn-001", txnId);
    }

    @Test
    @DisplayName("Should set player ID in MDC")
    void shouldSetPlayerId() {
        CorrelationIdUtil.setPlayerId(123L);
        String playerId = MDC.get("playerId");

        assertEquals("123", playerId);
    }

    @Test
    @DisplayName("Should handle null player ID gracefully")
    void shouldHandleNullPlayerId() {
        CorrelationIdUtil.setPlayerId(null);
        String playerId = MDC.get("playerId");

        assertNull(playerId);
    }

    @Test
    @DisplayName("Should clear wallet context")
    void shouldClearWalletContext() {
        CorrelationIdUtil.setTransactionId("txn-001");
        CorrelationIdUtil.setPlayerId(123L);

        CorrelationIdUtil.clearWalletContext();

        assertNull(MDC.get("transactionId"));
        assertNull(MDC.get("playerId"));
    }

    @Test
    @DisplayName("Should clear all MDC entries")
    void shouldClearAllMDCEntries() {
        CorrelationIdUtil.getOrCreateCorrelationId();
        CorrelationIdUtil.setTransactionId("txn-001");
        CorrelationIdUtil.setPlayerId(123L);

        CorrelationIdUtil.clear();

        assertNull(MDC.get("correlationId"));
        assertNull(MDC.get("transactionId"));
        assertNull(MDC.get("playerId"));
    }

    @Test
    @DisplayName("Should have all MDC values set for complete context")
    void shouldHaveCompleteContext() {
        String corrId = CorrelationIdUtil.getOrCreateCorrelationId();
        CorrelationIdUtil.setTransactionId("txn-123");
        CorrelationIdUtil.setPlayerId(456L);

        assertEquals(corrId, MDC.get("correlationId"));
        assertEquals("txn-123", MDC.get("transactionId"));
        assertEquals("456", MDC.get("playerId"));
    }
}
