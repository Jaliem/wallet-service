# Wallet Platform

A small e-wallet backend built with Java 17, Spring Boot, MySQL and RabbitMQ. I built it to practise the problems a payments backend has to get right: moving money safely under concurrency, retrying without double charging, and publishing events without notifying about transfers that rolled back.

## Services

| Service | What it does |
|---|---|
| `wallet-service` | REST API: create wallets, top up, transfer between wallets. MySQL storage. Publishes a `transfer.completed` event. |
| `notification-service` | Consumes `transfer.completed` from RabbitMQ and logs a notification. No shared code with wallet-service, only the JSON contract. |

## Run it

```bash
docker compose up --build
```

```bash
curl -s -X POST localhost:8080/wallets -H 'Content-Type: application/json' -d '{"ownerName":"Ayu"}'
curl -s -X POST localhost:8080/wallets -H 'Content-Type: application/json' -d '{"ownerName":"Budi"}'
curl -s -X POST localhost:8080/wallets/1/topup -H 'Content-Type: application/json' -d '{"amount":100000}'

curl -s -X POST localhost:8080/transfers \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: order-1001' \
  -d '{"fromWalletId":1,"toWalletId":2,"amount":25000}'
```

Send the last request twice: the second call returns the same transfer and the balance only changes once. Reuse the key with a different amount and you get `409`. Watch `docker compose logs notification-service` for the notification.

API docs (Swagger UI): http://localhost:8080/swagger-ui.html

Tests (no Docker needed): `mvn verify`.

## Design decisions

- **Transfers are one database transaction.** The debit, the credit and the transfer record commit together or not at all.
- **Row locks, always in id order.** Both wallets are locked with `SELECT ... FOR UPDATE` ordered by id, so A→B and B→A at the same time cannot deadlock, and two transfers cannot both spend the same balance.
- **Idempotency key.** Required `Idempotency-Key` header, stored with a unique constraint. The key is checked after the locks are taken, so parallel retries serialize and the second one sees the first one's result.
- **Events after commit.** The RabbitMQ message is sent in an `AFTER_COMMIT` listener, so a rolled-back transfer never produces a notification.
- **Money is `BigDecimal`** stored as `DECIMAL(19,2)`.

## Tests

- Unit tests (Mockito) for the transfer rules: insufficient funds, same wallet, unknown wallet, replay, key reuse.
- Concurrency tests against real transactions and locks: 8 parallel requests with one key debit once, opposing transfers do not deadlock and keep the total constant, and 20 parallel transfers from a wallet that can afford 3 succeed exactly 3 times.
- A contract test that the notification service can read wallet-service's JSON.

The integration tests run on H2 in MySQL mode so they work without Docker. They have not been run against real MySQL yet.

## Known limits

- **No outbox.** If RabbitMQ is down right after a commit, that event is lost. The fix is a transactional outbox table plus a relay.
- **No authentication**, and no check that a caller owns the wallet.
- **Schema comes from `ddl-auto: update`**, not migrations. Flyway would be next.
- Notification delivery is at-least-once, so a consumer must tolerate duplicates.
- Single wallet-service instance tested. Locks are in the database, so more instances should work, but I haven't tried it.
