package com.example.wallet.repository;

import com.example.wallet.model.WalletLedger;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface WalletLedgerRepository extends JpaRepository<WalletLedger, Long> {

    Optional<WalletLedger> findByTransactionId(String transactionId);
}
