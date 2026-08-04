# The Atomic Wallet Engine & Immutable Ledger

Build a high-throughput Player Wallet Service prototype that handles concurrent debits (bets) and credits (wins) from external game providers.

## Technical Description

1. Implement a WalletService with Debit, Credit, and GetBalance gRPC endpoints.
2. Maintain a `wallets` table and an immutable `wallet_ledger` transaction log. Transactions must never be updated or deleted; only appended.
3. Prevent negative balances and double-spending when receiving multiple concurrent requests for the same player. Use Redis for distributed locking or fast balance state checking, backed by atomic DB transactions.
4. Every debit/credit request includes a unique `transaction_id`. Duplicate requests must return the original result without re-executing the financial movement.
5. On successful wallet operations, publish a `WalletUpdatedEvent` to RabbitMQ for downstream analytics/fraud services.


## Bonus Points
1. Provide a docker-compose.yml that boots Spring Boot, Postgres, Redis, and RabbitMQ together with pre-seeded test data.
2. Include a brief README section explaining how to host this setup on AWS (e.g., ECS/EKS, RDS Aurora Postgres, ElastiCache Redis, Amazon MQ)