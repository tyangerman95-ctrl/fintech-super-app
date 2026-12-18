# FinTech Super App

> [!IMPORTANT]
> **This is a pet project with a single developer, so commits go straight to `main`.** In a team I would use short-lived branches, pull requests with a review, and a protected `main`.

A bank at the core, products around it: the same idea as Kaspi.kz, built as a portfolio project by one developer.

Three products work today: a **bank** (onboarding, accounts, transfers by phone, statements), a **marketplace** (shops, card purchases, refunds, seller payouts) and an **AI assistant** that answers questions about your own money and orders. The bank and the marketplace reuse the same internal platforms for the ledger, payments, notifications and identity. The marketplace was added without changing a line of production code in the ledger, payment or bank services.

The focus is what makes money software hard: no double charges, no lost events, and a clear answer to "what if it crashes right here?".

**Stack:** Java 21, Spring Boot 4.2, Spring Cloud Gateway, PostgreSQL, Kafka, Redis, Keycloak, OpenTelemetry + Jaeger, Prometheus + Grafana, Testcontainers, Pact, k6, Spring AI with Gemini. The web client is in Vue 3 and TypeScript.

> Licensed and third-party parts are simulated: the card acquirer is a local service, and push, SMS and e-mail messages are written to the log. No real money or card data is involved.

| Home | Transfer | Assistant |
|---|---|---|
| <img src="demo/screens/home.png" width="240" alt="Home page on a phone: balance, quick actions and latest operations"> | <img src="demo/screens/transfer.png" width="240" alt="Confirmation of a transfer: amount, recipient, account and fee"> | <img src="demo/screens/assistant.png" width="240" alt="The assistant answers how much was sent to Bob and how much is left"> |

![The market on a laptop in the dark theme](demo/screens/market.png)

## Quick start

You need Docker with Compose v2 and about 8 GB of memory for Docker. Java is not needed: services are built inside containers.

```bash
docker compose up -d --build --wait
```

The command returns when every service is healthy. The first run downloads images and dependencies, so it takes several minutes.

Open http://localhost:8080 and sign in as `alice` or `bob`, or register. Their local passwords are in `infra/keycloak/fintech-realm.json`. In the web client you become a client of the bank, open accounts, top them up, send money by phone number, and see the history and the notifications. In the market you buy with a test card, confirm the receipt or get a refund, or open your own shop and sell. The assistant answers questions such as "How much went out this month?". The client speaks Russian, Kazakh and English.

Then run the demo:

```bash
docker compose run --rm postman
```

Stop with `docker compose stop` (keeps everything; `docker compose start` continues) or `docker compose down -v` (deletes the data).

| What | Where |
|---|---|
| Web client | http://localhost:8080 |
| Bank API | http://localhost:8080/api/bank/swagger-ui.html |
| Marketplace API | http://localhost:8080/api/marketplace/swagger-ui.html |
| Notifications API | http://localhost:8080/api/notifications/swagger-ui.html |
| Assistant API | http://localhost:8080/api/assistant/swagger-ui.html |
| Grafana dashboard | http://localhost:3000 |
| Traces in Jaeger | http://localhost:16686 |
| Prometheus alerts | http://localhost:9090/alerts |

In Swagger UI press **Authorize** and sign in the same way.

The assistant needs a Gemini key: create one for free at https://aistudio.google.com/apikey, put `GEMINI_API_KEY=...` into a `.env` file and run `docker compose up -d`. Without a key it is turned off, and everything else works.

If a port is taken, stop the program that uses it. Only PostgreSQL can be moved: put `POSTGRES_PORT=5433` into a `.env` file (see `.env.example`).

## Architecture

```mermaid
flowchart TB
    browser([Browser]) -->|session cookie| gateway[gateway<br/>sessions, token check, rate limit]
    scripts([Scripts, Swagger UI]) -->|JWT| gateway
    gateway -->|static files| web[web<br/>Vue client]
    gateway -.->|sign in, tokens| keycloak[Keycloak]

    subgraph products [Products]
        bank[bank-service<br/>clients, transfers, statements]
        marketplace[marketplace-service<br/>shops, catalog, orders]
        assistant[assistant-service<br/>questions in plain words]
    end

    subgraph platforms [Platforms]
        processing[processing-service<br/>payments, refunds, saga]
        accounts[accounts-service<br/>double-entry ledger, holds]
        notification[notification-service<br/>templates, delivery, history]
        acquiring[acquiring-sim<br/>card charges, simulated]
    end

    gateway --> bank
    gateway --> marketplace
    gateway --> assistant
    gateway --> notification
    assistant -->|read only| bank
    assistant -->|read only| marketplace
    assistant -->|no personal data| gemini([Gemini])
    bank --> accounts
    bank --> processing
    marketplace --> accounts
    marketplace --> processing
    marketplace --> acquiring
    processing --> accounts

    accounts -.->|accounts.v1| kafka{{Kafka}}
    processing -.->|payments.v1| kafka
    bank -.->|notification.requested.v1| kafka
    marketplace -.->|notification.requested.v1| kafka
    kafka -.-> bank
    kafka -.-> notification
```

Solid lines are REST calls, dotted lines are Kafka events (and the sign-in).

- A **product** covers a complete user scenario. A **platform** serves products and is never exposed to the internet, except for the user's own notification history and settings.
- Every service owns its database. Services share technical libraries (`libs/`), never domain models.
- Every service checks tokens itself and accepts only tokens issued for it. The user is taken from the verified token, never from a request field.

### A transfer by phone

```mermaid
sequenceDiagram
    actor Alice
    participant B as bank-service
    participant P as processing-service
    participant A as accounts-service
    participant K as Kafka
    participant N as notification-service

    Alice->>B: POST /v1/transfers (Idempotency-Key)
    B->>B: short transaction: store the transfer
    B->>P: create payment (key derived from the transfer)
    P->>A: hold the money
    P->>A: capture: debit Alice, credit Bob
    P-->>B: CAPTURED
    B->>B: short transaction: link the payment
    B-->>Alice: COMPLETED
    A--)K: EntryPosted
    P--)K: PaymentCaptured
    K--)B: build the statement, request notifications
    B--)K: NotificationRequested
    K--)N: notify Alice and Bob
```

### A marketplace order

```mermaid
stateDiagram-v2
    direction LR
    [*] --> CHARGING_CARD
    CHARGING_CARD --> RECORDING_PAYMENT: card charged
    CHARGING_CARD --> FAILED: card declined
    RECORDING_PAYMENT --> PAID: money in escrow
    RECORDING_PAYMENT --> REVERSING_CHARGE: rejected
    REVERSING_CHARGE --> FAILED
    PAID --> PAYING_OUT: buyer confirmed receipt
    PAYING_OUT --> COMPLETED: seller paid
    PAID --> RETURNING_FUNDS: buyer asked for a refund
    RETURNING_FUNDS --> REFUNDING_CARD
    REFUNDING_CARD --> REFUNDED
```

Until the buyer confirms receipt, the money stays in the seller's escrow account. Each state in progress has exactly one remote call to make, so a crash at any point has one clear way to continue.

### A question to the assistant

```mermaid
sequenceDiagram
    actor Alice
    participant S as assistant-service
    participant G as Gemini
    participant K as Keycloak
    participant B as bank-service

    Alice->>S: How much did I transfer in December?
    S->>G: the question, the list of functions
    G-->>S: call periodTotals(1 December, 31 December)
    S->>K: exchange Alice's token for one that only the bank accepts
    S->>B: totals of Alice's accounts
    B-->>S: 9 000 KZT, most of it to Bob B.
    S->>G: 9000.00 KZT, most of it to person-1
    G-->>S: You transferred 9 000 ₸, mostly to person-1
    S-->>Alice: You transferred 9 000 ₸, mostly to Bob B.
```

The model has no access to anything. It can only ask for one of five functions, and all of them read. The bank counts the sums.

## What to look at

| Problem | Solution | Where |
|---|---|---|
| The client retries and pays twice | `Idempotency-Key` on every money request; services derive their own keys from it for the calls they make | `libs/idempotency` |
| Two transfers race for one balance | Double-entry ledger, row locks taken in a fixed order, and a database constraint that forbids a negative available balance | `services/accounts-service` |
| A service crashes halfway through a payment | Saga with the state stored before every step; a worker continues it, and an unknown outcome is checked, not guessed | `services/processing-service` |
| The database commits, but the event is lost | Transactional outbox; consumers drop duplicates | `libs/outbox` |
| A slow dependency blocks everything | No transaction is open during a remote call; timeouts, retries and circuit breakers | `services/bank-service`, `services/marketplace-service` |
| Something still cannot be finished | After the last retry it is parked, shown in a metric and raises an alert. Nothing is dropped silently | `infra/prometheus/rules` |
| A script on the page steals the token | The browser never gets one: the gateway signs the user in and keeps the tokens in Redis. The page has a strict Content Security Policy | `services/gateway` |
| The browser loses the answer to a payment | The client repeats the operation with the same key, also after a page reload, and asks for a new key only after a final answer | `web/src/shared/idempotency` |
| The AI invents a number or obeys a text it reads | Numbers come only from functions that read the caller's own data; there is no function that moves money; if a function fails, there is no answer | `services/assistant-service` |
| Personal data goes to the AI provider | Names, accounts, phones and cards are replaced by aliases and put back into the answer. A test reads everything that was sent | `services/assistant-service` |
| One team breaks another team's API | Consumer-driven contracts for REST and Kafka, verified in the build. The types of the web client are generated from the OpenAPI files | `contracts/` |

Money is stored as whole minor units (`1250000` is 12 500.00 KZT), never as floating-point numbers.

## Scenarios

| Command | What it shows |
|---|---|
| `docker compose run --rm postman` | The full Postman collection. You can also import `demo/fintech.postman_collection.json` into Postman and run it step by step |
| `bash demo/run.sh` | The same path with curl, with a check after every step: balances, a repeated request that pays once, refund, payout, statement, notifications, and a ledger that sums to zero |
| `bash demo/outage.sh` | Stops the card acquirer, then the payment platform, in the middle of work, and shows that orders finish by themselves and money moves once |

The scripts need Bash and curl (Git Bash on Windows). All of them can be run many times.

The simulated acquirer has one card token per outcome: `tok_success`, `tok_insufficient_funds`, `tok_expired_card`, `tok_delayed` (the bank confirms later) and `tok_timeout` (the card is charged, but the answer is lost).

<details>
<summary>The main calls by hand</summary>

```bash
GATEWAY=http://localhost:8080/api
TOKEN=$(curl -s -d grant_type=password -d client_id=fintech-dev -d username=alice -d "password=$ALICE_PASSWORD" \
  http://localhost:8180/realms/fintech/protocol/openid-connect/token | sed -E 's/.*"access_token":"([^"]*)".*/\1/')

post() {
  curl -s -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
    -H "Idempotency-Key: $(date +%s%N)" -d "$2" "$GATEWAY$1"; echo
}

post /bank/v1/clients '{"phone":"+77011234567","firstName":"Alice","lastName":"Smith"}'
post /bank/v1/accounts '{"currency":"KZT"}'
post /bank/v1/accounts/$ACCOUNT/top-ups '{"amount":5000000}'
post /bank/v1/transfers '{"fromAccountId":"'$ACCOUNT'","phone":"+77021234567","amount":1250000}'
post /marketplace/v1/orders '{"productId":"'$PRODUCT'","quantity":1,"cardToken":"tok_success"}'
```

Tokens live for 5 minutes.

</details>

## Load test

Scenario: transfers by phone between random pairs of 200 users, at a constant arrival rate, through the gateway. Everything, including k6, ran in Docker on one machine (16 CPUs, 8 GB for Docker) on 2026-12-14, so compare the setups with each other rather than reading the numbers as production capacity.

| Setup | Maximum rate | p95 at 100/s | p95 at 200/s |
|---|---|---|---|
| Baseline | 217/s | 56 ms | 265 ms |
| 3 instances of `processing-service` | 190/s | 53 ms | 1892 ms |
| Bank connection pool 30 instead of 10 | 300/s | 50 ms | 411 ms |
| **No transaction during the remote call, pool 10** | **275/s** | 83 ms | 448 ms |

No request failed in any run.

**What the numbers showed.** The payment service looked like the obvious thing to scale, and scaling it did not help. The metrics gave the reason: `bank-service` kept a database connection open while it waited for the payment service, so 10 connections and about 45 ms per transfer gave a limit of about 220 per second.

A larger pool gives a higher number, but it only moves the limit: PostgreSQL connections are scarce, and every new instance multiplies them. The fix was to split the transfer into two short transactions around the call. It also closed a crash window in which the money could move without the bank knowing.

**What the fix cost.** The bank no longer holds back the traffic, so the queue moved to the ledger (`accounts-service`). Latency at moderate load went up a little. At the highest steps some transfers were answered with `PROCESSING` instead of `COMPLETED`: 13 % of the whole run. All of them finished within about two minutes, and the ledger is the next place to work on.

![Grafana dashboard during a load test: 25, 50 and 100 transfers per second](demo/grafana-dashboard.png)

Run it yourself; the results appear in the terminal, in Grafana and in `load-tests/results/`:

```bash
docker compose run --rm k6
```

## Tests

```bash
sh ./mvnw verify
```

344 tests. They need Docker and a JDK 21 or newer. Integration tests run against real PostgreSQL, Kafka and Redis in Testcontainers. They cover parallel transfers, repeated requests, lost answers and interrupted operations, and check that the ledger balances. The same build generates the Pact contracts and verifies them against the providers.

The web client has its own checks (Node 24):

```bash
cd web && npm ci && npm run lint && npm test && npm run build
```

End-to-end scenarios run in Chrome against the running stack. New people register, send money, trade in the market and lose an answer on the way; no request is replaced by a stand-in. The pages are also checked against WCAG 2.2 AA in both themes and for overflow on a screen 320 px wide:

```bash
cd web && npm run e2e
```

The people and shops that the scenarios create stay in the local database. The screenshots above are taken by `npm run screenshots`, with real answers of the assistant.

## Path to production

The code is written so that the move is mostly infrastructure and configuration.

| Area | Now | In production | Already prepared |
|---|---|---|---|
| Runtime | Docker Compose, one instance each | Kubernetes, several instances | Stateless services, readiness probes, graceful shutdown, jobs that are safe on many instances |
| Database | One PostgreSQL server, a database per service | Separate clusters with replicas, backups and point-in-time recovery | Separate read connection (`DB_READ_HOST`), backward-compatible migrations |
| Kafka | One broker | Three brokers, replication 3 | `KAFKA_REPLICATION_FACTOR`, `KAFKA_MIN_INSYNC_REPLICAS`, 12 partitions per topic |
| Secrets | Local defaults in the repository | Vault or Kubernetes secrets, rotated | Every secret comes from an environment variable |
| Identity | Keycloak in development mode with test users | Keycloak cluster with its own database, HTTPS, no password grant | Own audience per service, client credentials between services |
| Network | All ports open on localhost, plain HTTP | Only the gateway is public, TLS everywhere, network policies | Services do not trust the network: each one checks tokens |
| Monitoring | Dashboard, 15 alert rules, traces in memory | Alertmanager with on-call, trace sampling and storage, log storage | Metrics, rules and dashboards are files; logs are structured JSON |
| Delivery | A GitHub Actions workflow builds and tests everything | Images per commit, deployment per service, gradual rollout | Every service builds alone; contracts catch breaking changes |

**Work that needs code**

1. **Ledger capacity.** Tune the pool and shorten the locks in `accounts-service`, then credit busy merchant accounts in batches, then shard by account. Every ledger entry already carries `account_id`, and no query joins accounts.
2. **Operations tools.** Parked payments and orders are replayed with SQL today. Support staff need an admin API with roles and an audit trail.
3. **Real partners.** A card acquirer with callbacks and daily reconciliation, identity verification (KYC), and SMS and push providers.
4. **Risk and compliance.** Antifraud checks and limits before a payment, data retention rules, and an external security review.

**Known limits**

- Opening an account and the simulated top-up still call the ledger inside a database transaction. They are rare operations, and they should follow the transfer pattern.
- Phone numbers are not verified.
- On the free tier Google may read the requests to Gemini. Accounts, phones, cards and the names of people the client has exchanged transfers with are hidden; any other name typed in a question is sent as it is. A real bank would need a paid plan or its own model.
- The marketplace has no cart, delivery, partial refunds or commission.
- The money that the acquirer owes the marketplace is tracked, but its transfer to a bank account is not modelled.

## Repository

```
services/      gateway, three products, three platforms and the acquirer simulator
libs/          shared technical code: idempotency, outbox, scheduling, security, observability
contracts/     Pact contracts between services, OpenAPI files of the public APIs
web/           web client (Vue), end-to-end scenarios in web/e2e
demo/          Postman collection, scenario scripts and screenshots
load-tests/    k6 scenario
infra/         PostgreSQL, Keycloak (with its theme), Prometheus, Grafana and Jaeger configuration
compose.yaml   the whole environment
```
