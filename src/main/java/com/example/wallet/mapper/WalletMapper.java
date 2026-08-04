package com.example.wallet.mapper;

import com.example.wallet.dto.GetBalanceResponseDto;
import com.example.wallet.dto.WalletOperationResponseDto;
import com.example.wallet.model.LedgerEntryType;
import com.example.wallet.model.Wallet;
import com.example.wallet.model.WalletLedger;

public class WalletMapper {

    private WalletMapper() {
    }

    public static WalletOperationResponseDto toOperationResponse(WalletLedger ledger, boolean duplicate) {
        return new WalletOperationResponseDto(
                ledger.getTransactionId(),
                ledger.getPlayerId(),
                ledger.getCurrency(),
                ledger.getAmount(),
                ledger.getBalanceBefore(),
                ledger.getBalanceAfter(),
                "SUCCESS",
                duplicate
        );
    }

    public static GetBalanceResponseDto toBalanceResponse(Wallet wallet) {
        return new GetBalanceResponseDto(
                wallet.getPlayerId(),
                wallet.getCurrency(),
                wallet.getBalance()
        );
    }

    public static long toDelta(LedgerEntryType entryType, long amount) {
        return entryType == LedgerEntryType.DEBIT ? -amount : amount;
    }
}
