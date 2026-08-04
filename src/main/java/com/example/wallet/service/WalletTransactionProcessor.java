package com.example.wallet.service;

import com.example.wallet.dto.GetBalanceResponseDto;
import com.example.wallet.dto.WalletOperationResponseDto;
import com.example.wallet.event.WalletUpdatedEvent;
import com.example.wallet.exception.WalletLockException;
import com.example.wallet.mapper.WalletMapper;
import com.example.wallet.model.LedgerEntryType;
import com.example.wallet.model.Wallet;
import com.example.wallet.repository.WalletRepository;
import com.example.wallet.util.CorrelationIdUtil;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.concurrent.TimeUnit;

/**
 * Orchestrates wallet transactions with distributed locking and event publishing.
 *
 * Flow:
 * 1. Acquire Redis distributed lock (prevents concurrent access to same player's wallet)
 * 2. Execute transaction (delegate to executor with @Transactional)
 * 3. Release lock atomically (Lua script ensures owner-only release)
 * 4. Publish event asynchronously (non-blocking, failures don't rollback DB)
 */
@Component
public class WalletTransactionProcessor {

    private static final Logger logger = LoggerFactory.getLogger(WalletTransactionProcessor.class);

    private final WalletRepository walletRepository;
    private final WalletTransactionExecutor executor;
    private final RedisTemplate<String, String> redisTemplate;
    private final RabbitTemplate rabbitTemplate;
    private final RedisScript<Long> releaseLockScript;

    private static final String LOCK_PREFIX = "wallet:lock:";
    private static final String EVENT_EXCHANGE = "wallet.events.exchange";
    private static final String EVENT_ROUTING_KEY = "wallet.updated";
    private static final long LOCK_TTL_SECONDS = 5L;

    public WalletTransactionProcessor(WalletRepository walletRepository,
                                      WalletTransactionExecutor executor,
                                      RedisTemplate<String, String> redisTemplate,
                                      RabbitTemplate rabbitTemplate,
                                      RedisScript<Long> releaseLockScript) {
        this.walletRepository = walletRepository;
        this.executor = executor;
        this.redisTemplate = redisTemplate;
        this.rabbitTemplate = rabbitTemplate;
        this.releaseLockScript = releaseLockScript;
    }

    public GetBalanceResponseDto getBalance(Long playerId) {
        logger.debug("Fetching balance for playerId={}", playerId);
        CorrelationIdUtil.setPlayerId(playerId);

        Wallet wallet = walletRepository.findByPlayerId(playerId)
                .orElseThrow(() -> {
                    logger.warn("Wallet not found for playerId={}", playerId);
                    return new EntityNotFoundException("Wallet not found for playerId=" + playerId);
                });

        logger.debug("Retrieved balance for playerId={}: balance={}, currency={}",
                playerId, wallet.getBalance(), wallet.getCurrency());
        return WalletMapper.toBalanceResponse(wallet);
    }

    /**
     * Process a wallet operation (debit or credit) with distributed locking.
     *
     * @throws WalletLockException if lock cannot be acquired within timeout
     */
    public WalletOperationResponseDto process(String transactionId,
                                              Long playerId,
                                              String currency,
                                              Long amount,
                                              String providerId,
                                              LedgerEntryType entryType) {
        CorrelationIdUtil.getOrCreateCorrelationId();
        CorrelationIdUtil.setTransactionId(transactionId);
        CorrelationIdUtil.setPlayerId(playerId);

        logger.info("Processing {} transaction for playerId={}, amount={}, currency={}",
                entryType, playerId, amount, currency);

        String lockKey = LOCK_PREFIX + playerId;
        String lockValue = transactionId; // Use transactionId as lock owner identifier

        // Attempt to acquire lock
        boolean locked = tryLock(lockKey, lockValue);
        if (!locked) {
            logger.warn("Failed to acquire lock for playerId={} after {} seconds. " +
                    "High contention or stale lock detected.", playerId, LOCK_TTL_SECONDS);
            throw new WalletLockException(playerId, LOCK_TTL_SECONDS * 1000);
        }

        logger.debug("Lock acquired for playerId={}", playerId);

        try {
            // Execute transaction within lock scope
            WalletOperationResponseDto response = executor.execute(
                    transactionId, playerId, currency, amount, providerId, entryType);

            logger.info("Transaction executed successfully. playerId={}, transactionId={}, " +
                    "balanceBefore={}, balanceAfter={}, duplicate={}",
                    playerId, transactionId, response.balanceBefore(), response.balanceAfter(),
                    response.duplicate());

            // Publish event only if this is not a duplicate
            if (!response.duplicate()) {
                publishEventAsync(response, providerId, entryType);
            }

            return response;

        } catch (Exception e) {
            logger.error("Transaction execution failed. playerId={}, transactionId={}", playerId, transactionId, e);
            throw e;
        } finally {
            // Always release lock, using atomic Lua script
            releaseLockSafely(lockKey, lockValue);
            CorrelationIdUtil.clearWalletContext();
        }
    }

    /**
     * Try to acquire distributed lock with 5 second TTL.
     * Returns immediately with true/false result.
     */
    private boolean tryLock(String key, String value) {
        try {
            Boolean acquired = redisTemplate.opsForValue()
                    .setIfAbsent(key, value, Duration.ofSeconds(LOCK_TTL_SECONDS));
            boolean success = Boolean.TRUE.equals(acquired);
            logger.debug("Lock acquisition attempt: key={}, acquired={}", key, success);
            return success;
        } catch (Exception e) {
            logger.error("Error acquiring lock for key={}", key, e);
            return false;
        }
    }

    /**
     * Release lock atomically using Lua script.
     * Only the lock owner (identified by value) can release it.
     * Prevents accidental release of locks owned by other requests.
     */
    private void releaseLockSafely(String key, String value) {
        try {
            Long result = redisTemplate.execute(releaseLockScript, Collections.singletonList(key), value);
            if (result == null || result == 0) {
                logger.warn("Lock release failed - lock was not owned by caller or already expired. " +
                        "key={}, value={}", key, value);
            } else {
                logger.debug("Lock released successfully. key={}", key);
            }
        } catch (Exception e) {
            logger.error("Error releasing lock for key={}. This is non-fatal but indicates Redis issues.", key, e);
            // Non-fatal: lock will expire naturally after 5 seconds
        }
    }

    /**
     * Publish WalletUpdatedEvent asynchronously.
     * Failures are logged but don't rollback the transaction.
     * This ensures committed DB transactions are never lost due to broker issues.
     */
    private void publishEventAsync(WalletOperationResponseDto r, String providerId, LedgerEntryType entryType) {
        try {
            WalletUpdatedEvent event = new WalletUpdatedEvent(
                    r.transactionId(),
                    r.playerId(),
                    providerId,
                    r.currency(),
                    entryType.name(),
                    r.amount(),
                    r.balanceAfter() - r.balanceBefore(),
                    r.balanceBefore(),
                    r.balanceAfter(),
                    LocalDateTime.now().toString()
            );

            rabbitTemplate.convertAndSend(EVENT_EXCHANGE, EVENT_ROUTING_KEY, event);
            logger.debug("Published WalletUpdatedEvent: transactionId={}, playerId={}", r.transactionId(), r.playerId());

        } catch (Exception e) {
            logger.warn("Failed to publish WalletUpdatedEvent. Transaction already committed. " +
                    "Manual review may be needed. transactionId={}, playerId={}", r.transactionId(), r.playerId(), e);
            // Exception is swallowed - RabbitMQ failure must not affect DB transaction
        }
    }
}
