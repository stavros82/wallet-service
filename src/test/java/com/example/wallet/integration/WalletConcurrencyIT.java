package com.example.wallet.integration;

import com.example.wallet.grpc.GetBalanceRequest;
import com.example.wallet.grpc.WalletOperationRequest;
import com.example.wallet.grpc.WalletOperationResponse;
import com.example.wallet.grpc.WalletServiceGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.StatusRuntimeException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Concurrency integration tests against the running application.
 * Prerequisites: docker-compose up -d && mvn spring-boot:run
 */
class WalletConcurrencyIT {

    private static final String HOST         = "localhost";
    private static final int    GRPC_PORT    = 9090;
    private static final long   PLAYER_ID    = 1L;
    private static final String CURRENCY     = "USD";
    private static final int    THREADS      = 10;
    private static final long   DEBIT_AMOUNT = 1_000L;
    private static final long   CREDIT_AMOUNT = 5_000L;

    private static ManagedChannel                              channel;
    private static WalletServiceGrpc.WalletServiceBlockingStub stub;

    @BeforeAll
    static void setUp() {
        channel = ManagedChannelBuilder.forAddress(HOST, GRPC_PORT)
                .usePlaintext()
                .build();
        stub = WalletServiceGrpc.newBlockingStub(channel);
    }

    @AfterAll
    static void tearDown() throws InterruptedException {
        channel.shutdown().awaitTermination(5, TimeUnit.SECONDS);
    }

    // -------------------------------------------------------------------------
    // Concurrent debits — balance must never go negative, no lost updates
    // -------------------------------------------------------------------------
    @Test
    void concurrentDebits_balanceNeverNegative() throws InterruptedException {
        long balanceBefore = getBalance(PLAYER_ID);
        int  maxAffordable = (int) (balanceBefore / DEBIT_AMOUNT);
        int  attempts      = Math.min(THREADS, maxAffordable + 2);

        CountDownLatch ready = new CountDownLatch(attempts);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done  = new CountDownLatch(attempts);

        AtomicInteger succeeded = new AtomicInteger();
        List<String>  errors    = Collections.synchronizedList(new ArrayList<>());
        ExecutorService pool    = Executors.newFixedThreadPool(attempts);

        for (int i = 0; i < attempts; i++) {
            String txnId = "txn-debit-" + UUID.randomUUID();
            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    WalletOperationResponse response = stub.debit(WalletOperationRequest.newBuilder()
                            .setTransactionId(txnId)
                            .setPlayerId(PLAYER_ID)
                            .setCurrency(CURRENCY)
                            .setAmount(DEBIT_AMOUNT)
                            .setProviderId("test")
                            .build());
                    assertThat(response.getBalanceAfter()).isGreaterThanOrEqualTo(0);
                    succeeded.incrementAndGet();
                } catch (StatusRuntimeException e) {
                    assertThat(e.getStatus().getCode())
                            .isIn(io.grpc.Status.Code.FAILED_PRECONDITION, io.grpc.Status.Code.RESOURCE_EXHAUSTED);
                } catch (Exception e) {
                    errors.add(e.getMessage());
                } finally {
                    done.countDown();
                }
            });
        }

        ready.await();
        start.countDown();
        done.await(30, TimeUnit.SECONDS);
        pool.shutdown();

        assertThat(errors).isEmpty();

        long balanceAfter    = getBalance(PLAYER_ID);
        long expectedBalance = balanceBefore - ((long) succeeded.get() * DEBIT_AMOUNT);
        assertThat(balanceAfter).isEqualTo(expectedBalance);
        assertThat(balanceAfter).isGreaterThanOrEqualTo(0);
    }

    // -------------------------------------------------------------------------
    // Concurrent credits — every credit must be applied exactly once
    // -------------------------------------------------------------------------
    @Test
    void concurrentCredits_allAppliedExactlyOnce() throws InterruptedException {
        long balanceBefore = getBalance(PLAYER_ID);

        CountDownLatch ready = new CountDownLatch(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done  = new CountDownLatch(THREADS);

        AtomicLong   totalCredited = new AtomicLong();
        List<String> errors        = Collections.synchronizedList(new ArrayList<>());
        ExecutorService pool       = Executors.newFixedThreadPool(THREADS);

        for (int i = 0; i < THREADS; i++) {
            String txnId = "txn-credit-" + UUID.randomUUID();
            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    WalletOperationResponse response = creditWithRetry(txnId);
                    assertThat(response.getDuplicate()).isFalse();
                    totalCredited.addAndGet(CREDIT_AMOUNT);
                } catch (Exception e) {
                    errors.add(e.getMessage());
                } finally {
                    done.countDown();
                }
            });
        }

        ready.await();
        start.countDown();
        done.await(30, TimeUnit.SECONDS);
        pool.shutdown();

        assertThat(errors).isEmpty();
        assertThat(getBalance(PLAYER_ID)).isEqualTo(balanceBefore + totalCredited.get());
    }

    // -------------------------------------------------------------------------
    // Duplicate requests — same transaction_id must never re-execute
    // -------------------------------------------------------------------------
    @Test
    void duplicateTransactions_returnOriginalResultWithoutReExecution() throws InterruptedException {
        String sharedTxnId = "txn-duplicate-" + UUID.randomUUID();

        WalletOperationResponse original = creditWithRetry(sharedTxnId);
        assertThat(original.getDuplicate()).isFalse();

        CountDownLatch start      = new CountDownLatch(1);
        CountDownLatch done       = new CountDownLatch(THREADS);
        AtomicInteger  duplicates = new AtomicInteger();
        List<String>   errors     = Collections.synchronizedList(new ArrayList<>());
        ExecutorService pool      = Executors.newFixedThreadPool(THREADS);

        for (int i = 0; i < THREADS; i++) {
            pool.submit(() -> {
                try {
                    start.await();
                    WalletOperationResponse response = creditWithRetry(sharedTxnId);
                    assertThat(response.getTransactionId()).isEqualTo(sharedTxnId);
                    assertThat(response.getBalanceAfter()).isEqualTo(original.getBalanceAfter());
                    if (response.getDuplicate()) duplicates.incrementAndGet();
                } catch (Exception e) {
                    errors.add(e.getMessage());
                } finally {
                    done.countDown();
                }
            });
        }

        start.countDown();
        done.await(30, TimeUnit.SECONDS);
        pool.shutdown();

        assertThat(errors).isEmpty();
        assertThat(duplicates.get()).isEqualTo(THREADS);
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------
    private WalletOperationResponse creditWithRetry(String txnId) throws InterruptedException {
        int maxRetries = 10;
        for (int attempt = 0; attempt < maxRetries; attempt++) {
            try {
                return stub.credit(WalletOperationRequest.newBuilder()
                        .setTransactionId(txnId)
                        .setPlayerId(PLAYER_ID)
                        .setCurrency(CURRENCY)
                        .setAmount(CREDIT_AMOUNT)
                        .setProviderId("test")
                        .build());
            } catch (StatusRuntimeException e) {
                if ((e.getStatus().getCode() == io.grpc.Status.Code.FAILED_PRECONDITION ||
                     e.getStatus().getCode() == io.grpc.Status.Code.INTERNAL)
                        && attempt < maxRetries - 1) {
                    Thread.sleep(200L * (attempt + 1));
                } else {
                    throw e;
                }
            }
        }
        throw new IllegalStateException("Max retries exceeded for txnId=" + txnId);
    }
    private long getBalance(long playerId) {
        return stub.getBalance(GetBalanceRequest.newBuilder()
                .setPlayerId(playerId)
                .build())
                .getBalance();
    }
}
