package com.example.wallet.exception;

import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.dao.DataIntegrityViolationException;

import static org.junit.jupiter.api.Assertions.*;

class GrpcExceptionTranslatorTest {

    private GrpcExceptionTranslator translator;

    @BeforeEach
    void setUp() {
        translator = new GrpcExceptionTranslator();
    }

    @Test
    void insufficientFundsShouldMapToFailedPrecondition() {
        InsufficientFundsException e = new InsufficientFundsException(1L, 100L, 200L);
        StatusRuntimeException result = translator.toStatusRuntimeException(e);

        assertEquals(Status.FAILED_PRECONDITION.getCode(), result.getStatus().getCode());
        assertTrue(result.getStatus().getDescription().contains("Insufficient funds"));
    }

    @Test
    void currencyMismatchShouldMapToInvalidArgument() {
        CurrencyMismatchException e = new CurrencyMismatchException(1L, "USD", "EUR");
        StatusRuntimeException result = translator.toStatusRuntimeException(e);

        assertEquals(Status.INVALID_ARGUMENT.getCode(), result.getStatus().getCode());
        assertTrue(result.getStatus().getDescription().contains("Currency mismatch"));
    }

    @Test
    void walletLockShouldMapToUnavailable() {
        WalletLockException e = new WalletLockException(1L, 5000);
        StatusRuntimeException result = translator.toStatusRuntimeException(e);

        assertEquals(Status.UNAVAILABLE.getCode(), result.getStatus().getCode());
        assertTrue(result.getStatus().getDescription().contains("Wallet is busy"));
    }

    @Test
    void entityNotFoundShouldMapToNotFound() {
        EntityNotFoundException e = new EntityNotFoundException("Wallet not found");
        StatusRuntimeException result = translator.toStatusRuntimeException(e);

        assertEquals(Status.NOT_FOUND.getCode(), result.getStatus().getCode());
    }

    @Test
    void illegalArgumentShouldMapToInvalidArgument() {
        IllegalArgumentException e = new IllegalArgumentException("Invalid input");
        StatusRuntimeException result = translator.toStatusRuntimeException(e);

        assertEquals(Status.INVALID_ARGUMENT.getCode(), result.getStatus().getCode());
    }

    @Test
    void illegalStateShouldMapToFailedPrecondition() {
        IllegalStateException e = new IllegalStateException("Invalid state");
        StatusRuntimeException result = translator.toStatusRuntimeException(e);

        assertEquals(Status.FAILED_PRECONDITION.getCode(), result.getStatus().getCode());
    }

    @Test
    void dataIntegrityViolationShouldMapToAlreadyExists() {
        DataIntegrityViolationException e = new DataIntegrityViolationException("Duplicate key");
        StatusRuntimeException result = translator.toStatusRuntimeException(e);

        assertEquals(Status.ALREADY_EXISTS.getCode(), result.getStatus().getCode());
    }

    @Test
    void unknownExceptionShouldMapToInternal() {
        RuntimeException e = new RuntimeException("Unknown error");
        StatusRuntimeException result = translator.toStatusRuntimeException(e);

        assertEquals(Status.INTERNAL.getCode(), result.getStatus().getCode());
    }
}
