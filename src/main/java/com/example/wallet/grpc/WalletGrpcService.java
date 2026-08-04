package com.example.wallet.grpc;

import com.example.wallet.dto.GetBalanceResponseDto;
import com.example.wallet.dto.WalletOperationResponseDto;
import com.example.wallet.exception.GrpcExceptionTranslator;
import com.example.wallet.service.WalletService;
import com.example.wallet.util.CorrelationIdUtil;
import io.grpc.stub.StreamObserver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.grpc.server.service.GrpcService;

/**
 * gRPC endpoint for wallet operations.
 * Handles Debit, Credit, and GetBalance RPC calls.
 *
 * All requests are assigned a correlation ID for distributed tracing.
 */
@GrpcService
public class WalletGrpcService extends WalletServiceGrpc.WalletServiceImplBase {

    private static final Logger logger = LoggerFactory.getLogger(WalletGrpcService.class);

    private final WalletService walletService;
    private final GrpcExceptionTranslator exceptionTranslator;

    public WalletGrpcService(WalletService walletService,
                             GrpcExceptionTranslator exceptionTranslator) {
        this.walletService = walletService;
        this.exceptionTranslator = exceptionTranslator;
    }

    /**
     * Debit RPC - Subtract funds from player's wallet (bet placement).
     *
     * @param request Debit request with transactionId, playerId, currency, amount
     * @param responseObserver Response stream for gRPC response
     */
    @Override
    public void debit(WalletOperationRequest request, StreamObserver<WalletOperationResponse> responseObserver) {
        String correlationId = CorrelationIdUtil.getOrCreateCorrelationId();
        logger.info("[{}] Debit request received: transactionId={}, playerId={}, amount={}",
                correlationId, request.getTransactionId(), request.getPlayerId(), request.getAmount());

        try {
            WalletOperationResponseDto response = walletService.debit(
                    request.getTransactionId(),
                    request.getPlayerId(),
                    request.getCurrency(),
                    request.getAmount(),
                    request.getProviderId()
            );

            responseObserver.onNext(toGrpcResponse(response));
            responseObserver.onCompleted();
            logger.info("[{}] Debit completed successfully: transactionId={}, status={}",
                    correlationId, request.getTransactionId(), response.status());

        } catch (Exception e) {
            logger.error("[{}] Debit failed with error: transactionId={}, playerId={}",
                    correlationId, request.getTransactionId(), request.getPlayerId(), e);
            responseObserver.onError(exceptionTranslator.toStatusRuntimeException(e));
        }
    }

    /**
     * Credit RPC - Add funds to player's wallet (win payout).
     *
     * @param request Credit request with transactionId, playerId, currency, amount
     * @param responseObserver Response stream for gRPC response
     */
    @Override
    public void credit(WalletOperationRequest request, StreamObserver<WalletOperationResponse> responseObserver) {
        String correlationId = CorrelationIdUtil.getOrCreateCorrelationId();
        logger.info("[{}] Credit request received: transactionId={}, playerId={}, amount={}",
                correlationId, request.getTransactionId(), request.getPlayerId(), request.getAmount());

        try {
            WalletOperationResponseDto response = walletService.credit(
                    request.getTransactionId(),
                    request.getPlayerId(),
                    request.getCurrency(),
                    request.getAmount(),
                    request.getProviderId()
            );

            responseObserver.onNext(toGrpcResponse(response));
            responseObserver.onCompleted();
            logger.info("[{}] Credit completed successfully: transactionId={}, status={}",
                    correlationId, request.getTransactionId(), response.status());

        } catch (Exception e) {
            logger.error("[{}] Credit failed with error: transactionId={}, playerId={}",
                    correlationId, request.getTransactionId(), request.getPlayerId(), e);
            responseObserver.onError(exceptionTranslator.toStatusRuntimeException(e));
        }
    }

    /**
     * GetBalance RPC - Retrieve current balance for a player.
     *
     * @param request Get balance request with playerId
     * @param responseObserver Response stream for gRPC response
     */
    @Override
    public void getBalance(GetBalanceRequest request, StreamObserver<GetBalanceResponse> responseObserver) {
        String correlationId = CorrelationIdUtil.getOrCreateCorrelationId();
        logger.debug("[{}] GetBalance request received: playerId={}", correlationId, request.getPlayerId());

        try {
            GetBalanceResponseDto response = walletService.getBalance(request.getPlayerId());

            responseObserver.onNext(GetBalanceResponse.newBuilder()
                    .setPlayerId(response.playerId())
                    .setCurrency(response.currency())
                    .setBalance(response.balance())
                    .build());
            responseObserver.onCompleted();
            logger.debug("[{}] GetBalance completed: playerId={}, balance={}",
                    correlationId, request.getPlayerId(), response.balance());

        } catch (Exception e) {
            logger.error("[{}] GetBalance failed: playerId={}", correlationId, request.getPlayerId(), e);
            responseObserver.onError(exceptionTranslator.toStatusRuntimeException(e));
        }
    }

    /**
     * Convert WalletOperationResponseDto to gRPC protobuf message.
     */
    private WalletOperationResponse toGrpcResponse(WalletOperationResponseDto response) {
        return WalletOperationResponse.newBuilder()
                .setTransactionId(response.transactionId())
                .setPlayerId(response.playerId())
                .setCurrency(response.currency())
                .setAmount(response.amount())
                .setBalanceBefore(response.balanceBefore())
                .setBalanceAfter(response.balanceAfter())
                .setStatus(response.status())
                .setDuplicate(response.duplicate())
                .build();
    }
}
