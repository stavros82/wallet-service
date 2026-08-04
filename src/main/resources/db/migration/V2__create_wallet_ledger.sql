CREATE TABLE wallet_ledger (
    ledger_id      BIGSERIAL    NOT NULL,
    transaction_id VARCHAR(100) NOT NULL,
    player_id      BIGINT       NOT NULL,
    currency       VARCHAR(3)   NOT NULL,
    entry_type     VARCHAR(20)  NOT NULL,
    amount         BIGINT       NOT NULL,
    delta          BIGINT       NOT NULL,
    balance_before BIGINT       NOT NULL,
    balance_after  BIGINT       NOT NULL,
    provider_id    VARCHAR(100),
    created_at     TIMESTAMP    NOT NULL DEFAULT NOW(),
    CONSTRAINT pk_wallet_ledger             PRIMARY KEY (ledger_id),
    CONSTRAINT uk_wallet_ledger_transaction_id UNIQUE (transaction_id),
    CONSTRAINT fk_wallet_ledger_player      FOREIGN KEY (player_id) REFERENCES wallets (player_id),
    CONSTRAINT chk_wallet_ledger_entry_type CHECK (entry_type IN ('DEBIT', 'CREDIT')),
    CONSTRAINT chk_wallet_ledger_amount     CHECK (amount > 0)
);

CREATE INDEX idx_wallet_ledger_player_created ON wallet_ledger (player_id, created_at);
