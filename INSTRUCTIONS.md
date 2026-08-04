# Wallet Service — Developer Guide

## Overview

A high-throughput gRPC wallet service that handles concurrent debits and credits from external game providers.
It guarantees no negative balances, no double-spending, and exactly-once transaction processing under concurrent load.

**Stack:** Java 21 · Spring Boot 3.3.2 · gRPC 1.70.0 · PostgreSQL 16 · Redis 7 · RabbitMQ 3

---

## Architecture

```
Game Provider
     │
     │ gRPC (plaintext, port 9090)
     ▼
┌─────────────────────────────────────────────────────┐
│                  WalletGrpcService                  │  ← gRPC endpoint layer
│         Debit / Credit / GetBalance                 │
└────────────────────┬────────────────────────────────┘
                     │
                     ▼
┌─────────────────────────────────────────────────────┐
│                  WalletServiceImpl                  │  ← Thin facade, routes to processor
└────────────────────┬────────────────────────────────┘
                     │
                     ▼
┌─────────────────────────────────────────────────────┐
│              WalletTransactionProcessor             │  ← Redis distributed lock + RabbitMQ publish
│   1. Acquire Redis lock (wallet:lock:{playerId})    │
│   2. Delegate to executor                           │
│   3. Release lock                                   │
│   4. Publish WalletUpdatedEvent to RabbitMQ         │
└────────────────────┬────────────────────────────────┘
                     │
                     ▼
┌─────────────────────────────────────────────────────┐
│             WalletTransactionExecutor               │  ← @Transactional orchestrator
│   1. IdempotencyService  → duplicate check          │
│   2. WalletLedgerService → balance update + ledger  │
└──────────┬──────────────────────────┬───────────────┘
           │                          │
           ▼                          ▼
┌──────────────────┐      ┌───────────────────────────┐
│ IdempotencyService│      │    WalletLedgerService    │
│                  │      │                           │
│ Checks           │      │ - Pessimistic lock on row │
│ wallet_ledger    │      │ - Validates currency      │
│ for existing     │      │ - Checks balance >= 0     │
│ transaction_id   │      │ - Updates wallets table   │
└──────────────────┘      │ - Appends to wallet_ledger│
                          └───────────────────────────┘
                                       │
                          ┌────────────┴────────────┐
                          ▼                         ▼
                     PostgreSQL                  PostgreSQL
                      wallets               wallet_ledger
```

### Concurrency Strategy

Two layers protect against race conditions:

1. **Redis distributed lock** (`SETNX` with 5s TTL) — prevents two requests for the same player from entering the DB transaction simultaneously
2. **PostgreSQL pessimistic lock** (`SELECT FOR UPDATE`) — secondary guard inside the transaction ensuring atomic balance reads and writes
3. **Unique constraint** on `wallet_ledger.transaction_id` — last line of defence against duplicate ledger entries under extreme race conditions

### Idempotency

Every request carries a `transaction_id`. Before any DB write, `IdempotencyService` checks if that ID already exists in `wallet_ledger`. If it does, the original result is returned immediately with `duplicate=true`. No money moves twice.

### Immutable Ledger

`wallet_ledger` is append-only — no UPDATE or DELETE is ever issued against it. Every financial movement is permanently recorded with `balance_before` and `balance_after`.

### RabbitMQ Events

After a successful (non-duplicate) transaction commits, a `WalletUpdatedEvent` is published to exchange `wallet.events.exchange` with routing key `wallet.updated`. The publish happens **outside** the DB transaction and exceptions are swallowed — a broker failure never rolls back a committed transaction.


## Running the Service

### Prerequisites
- Docker Desktop
- Java 21 (for local run only)
- Maven 3.9+ (for local run only)

### Full Stack with Docker (recommended)

```bash
# Start everything (Postgres, Redis, RabbitMQ, wallet-service)
docker compose up -d

# View logs
docker compose logs -f wallet-service

# Reset to initial seed data (wipes all volumes)
docker compose down -v && docker compose up -d

# Stop everything
docker compose down
```

Service is ready when logs show:
```
gRPC Server started, listening on address: [/[0:0:0:0:0:0:0:0%0]:9090]
```

### Local Run (IDE / Maven)

Start dependencies only:
```bash
docker compose up -d postgres redis rabbitmq
```

Then run the Spring Boot app from your IDE or:
```bash
./mvnw spring-boot:run
```

Environment defaults in `application.yml` point to `localhost` so no env vars needed locally.

---

## Building

```bash
# Build JAR (skips tests)
./mvnw package -DskipTests

# Build and run tests
./mvnw verify

# Build Docker image only
docker build -t wallet-service .
```

> The `Dockerfile` uses a two-stage build. The first stage rewrites `pom.xml` with `sed` to replace `windows-x86_64` with `linux-x86_64` for the protoc compiler before running Maven. The local `pom.xml` keeps `windows-x86_64` for local development on Windows.

---

## Testing

### Insomnia (manual, interactive)

The collection is at `insomnia/Insomnia.yaml`.

**Import:**
1. Open Insomnia → File → Import → select `insomnia/Insomnia.yaml`
2. When prompted to select a proto file, point it to `src/main/proto/wallet.proto`
3. The `Base Environment` is pre-configured with `grpc_host: localhost` and `grpc_port: 9090`
4. Make sure the service is running, then click any request and hit **Send**

**Requests included:**

| Request | Description |
|---|---|
| GetBalance — player 1 | USD wallet |
| GetBalance — player 2 | EUR wallet |
| GetBalance — player 3 | GBP wallet, zero balance |
| GetBalance — player not found | Expects `NOT_FOUND` |
| Credit — player 1 | Fresh credit, change `transaction_id` each run |
| Credit — duplicate | Same `transaction_id`, expects `duplicate=true` |
| Debit — player 1 | Fresh debit, change `transaction_id` each run |
| Debit — duplicate | Same `transaction_id`, expects `duplicate=true` |
| Debit — insufficient funds | Expects `FAILED_PRECONDITION` |
| Debit — currency mismatch | Expects `INVALID_ARGUMENT` |


> Note: Insomnia Runner executes requests sequentially, not in parallel. For true concurrency testing use `test.ps1`.

---

### Automated test scripts

```bash
# PowerShell — full suite including concurrency and idempotency tests
powershell -ExecutionPolicy Bypass -File test.ps1

# CMD — basic scenarios only
test.bat
```

`test.ps1` auto-downloads `grpcurl.exe` to the project root if not present.

### Test scenarios covered

| Scenario | Expected |
|---|---|
| GetBalance existing player | 200 with balance |
| GetBalance unknown player | NOT_FOUND |
| Credit unique transaction | SUCCESS, duplicate=false |
| Credit same transaction_id again | SUCCESS, duplicate=true |
| Debit with sufficient funds | SUCCESS |
| Debit same transaction_id again | SUCCESS, duplicate=true |
| Debit insufficient funds | FAILED_PRECONDITION |
| Debit currency mismatch | INVALID_ARGUMENT |
| 10 concurrent debits same player | All succeed, balance exact, never negative |
| 10 concurrent credits same player | All succeed, balance exact |
| 10 concurrent requests same transaction_id | All return duplicate=true |

---

## Debugging

### Check service health

```bash
# RabbitMQ management UI (guest / guest)
start http://localhost:15672

# Connect to Postgres
docker exec -it wallet-postgres psql -U walletuser -d walletdb

# Check balances
SELECT * FROM wallets;

# Check ledger
SELECT * FROM wallet_ledger ORDER BY created_at DESC LIMIT 20;

# Redis — check active locks
docker exec -it wallet-redis redis-cli KEYS "wallet:lock:*"

# Redis — watch lock acquire/release in real time (run while test.ps1 is executing)
docker exec -it wallet-redis redis-cli MONITOR
```

### Common errors

| Error | Cause | Fix |
|---|---|---|
| `HTTP/2 client preface string missing` | Client connecting with TLS to plaintext port | Use `grpc://` not `grpcs://`, or enable `-plaintext` flag |
| `Wallet is busy for playerId=X` | Redis lock held (another request in flight or stale lock) | Wait 5s for TTL expiry, or `redis-cli DEL wallet:lock:X` |
| `Flyway checksum mismatch` | Migration file edited after it was applied | Update checksum in `flyway_schema_history` or run `docker compose down -v` |
| `Currency mismatch` | Request currency doesn't match wallet currency | Use the correct currency for the player (see seed data) |

### Logging

Application logs at `DEBUG` for `com.example.wallet` and `INFO` for Spring.
To increase verbosity temporarily:



Or set in `application.yml`:
```yaml
logging:
  level:
    com.example.wallet: TRACE
    org.springframework.transaction: DEBUG
```



