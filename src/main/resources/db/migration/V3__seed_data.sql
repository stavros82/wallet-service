INSERT INTO wallets (player_id, currency, balance, version, updated_at) VALUES
    (1, 'USD', 100000, 0, NOW()),
    (2, 'EUR', 250000, 0, NOW()),
    (3, 'GBP',      0, 0, NOW())
ON CONFLICT (player_id) DO NOTHING;

INSERT INTO wallet_ledger (transaction_id, player_id, currency, entry_type, amount, delta, balance_before, balance_after, provider_id, created_at) VALUES
    ('txn-seed-001', 1, 'USD', 'CREDIT', 100000, 100000,      0, 100000, 'seed', NOW()),
    ('txn-seed-002', 2, 'EUR', 'CREDIT', 250000, 250000,      0, 250000, 'seed', NOW())
ON CONFLICT (transaction_id) DO NOTHING;
