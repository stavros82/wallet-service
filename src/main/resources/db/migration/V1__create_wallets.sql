CREATE TABLE wallets (
    player_id  BIGINT       NOT NULL,
    currency   VARCHAR(3)   NOT NULL,
    balance    BIGINT       NOT NULL DEFAULT 0,
    version    BIGINT       NOT NULL DEFAULT 0,
    updated_at TIMESTAMP    NOT NULL DEFAULT NOW(),
    CONSTRAINT pk_wallets PRIMARY KEY (player_id),
    CONSTRAINT chk_wallets_balance CHECK (balance >= 0)
);
