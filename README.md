# PayForge

[![CI](https://github.com/Shreeharinadig/payforge/actions/workflows/ci.yml/badge.svg)](https://github.com/Shreeharinadig/payforge/actions/workflows/ci.yml)

A payment gateway **simulator** built with Java 21, Spring Boot and PostgreSQL. Pretend money and
test data only: it does not connect to real banks and is not for real payments.

**[Try the live demo](https://payforge-al31.onrender.com/swagger-ui.html)** (Swagger UI). It runs on a
free host that sleeps when idle, so the first load can take a few minutes. Anyone can register, so
use made-up data only.

Merchants register, create orders, take payments through a simulated bank, and refund them. The
project is about the hard parts of payment software: paying an order exactly once, safe retries,
refunds that never exceed the payment, and a ledger that cannot be edited. Each of these has a
test that tries to break it with simultaneous requests.

![PayForge API in Swagger UI](docs/images/swagger-ui.png)

## What it does

- Merchants register and log in (BCrypt password hashes, signed access tokens, login rate limit).
- Merchants create orders and pay them. The simulated bank approves, declines, or gives no answer.
- Payments can be refunded in several parts, up to the amount paid.
- Every captured payment and refund is recorded in a double-entry ledger.
- A merchant can see only its own data. An admin role can see everything.
- Interactive API documentation with Swagger UI, health and metrics endpoints, request ids in the logs.

## Design decisions worth a look

| Problem | How it is handled | How it is checked |
|---|---|---|
| The same order paid twice by simultaneous requests | The order row is locked while the payment is created. A partial unique index in PostgreSQL allows only one live payment per order, even if the code were wrong. | 8 simultaneous payments for one order: exactly one succeeds |
| A client retries a request that may have worked | `Idempotency-Key` header. The key and a SHA-256 fingerprint of the request are stored. Same key and request returns the original result. Same key with different content is rejected with 422. | Retries, reused keys, and 8 simultaneous requests with one key |
| Refunds adding up to more than was paid | The payment row is locked, then the refunded total is added up before saving. | 12 simultaneous refunds of 100 on a payment of 500: exactly 5 succeed |
| Money records being changed after the fact | Double-entry ledger. Debits must equal credits. Database triggers refuse any UPDATE or DELETE on ledger rows. | Unbalanced entries rejected; direct SQL edits refused |
| The bank does not answer | The payment becomes `UNKNOWN`, not failed or successful. No ledger entries are written and a second payment is blocked. | A timeout, an error status, an unreadable reply and a refused connection all give `UNKNOWN` |
| A slow bank holding database locks | A payment runs in three phases: save as `PROCESSING` (locked), call the bank (nothing locked), save the result. | Follows from the design. There is no test that proves no lock is held during the bank call. |
| One merchant reading another's data | Services answer "not found" for someone else's data, so its existence is not revealed. | Tests across merchants, orders, payments and refunds |
| N+1 queries when listing payments | An entity graph loads orders in the same query, and refund totals come from one grouped query. | A test counts SQL statements for 3 payments and for 8 and requires the same number |
| Rounding errors in money | Amounts are whole numbers of the smallest unit (`long` paise), never `float` or `double`. | Validation tests |
| Password guessing | 5 wrong passwords per email and address, or 30 per address, block further attempts for 15 minutes (HTTP 429). | Unit tests with a movable clock, plus API tests |

## How a payment works

```mermaid
sequenceDiagram
    participant C as Client
    participant A as PayForge API
    participant D as PostgreSQL
    participant B as Bank (simulated)
    C->>A: POST /api/v1/orders/{id}/payments (Idempotency-Key)
    A->>D: lock order, save payment as PROCESSING
    Note over A,D: transaction 1 ends, lock released
    A->>B: charge
    B-->>A: approved, declined, or no answer
    A->>D: save result, mark order paid, write ledger entries
    Note over A,D: transaction 2
    A-->>C: 201 with the payment (CAPTURED, FAILED or UNKNOWN)
```

The simulated bank is predictable, so every outcome can be tested: an amount above `10000000` is
declined; `99999` is approved and `99998` declined, but in both cases the answer is lost and the
payment is `UNKNOWN` until you resolve it; anything else is approved. Amounts are in the
smallest unit, so `5000` means INR 50.00.

## API at a glance

| Method and path | Purpose | Access |
|---|---|---|
| `POST /api/v1/merchants` | Register a merchant with a password | Public |
| `POST /api/v1/auth/login` | Log in, get an access token | Public |
| `POST /api/v1/admin/auth/login` | Admin login | Public |
| `GET /api/v1/merchants/{id}`, `PUT`, `PATCH`, `DELETE` | Read or change your own merchant | Token |
| `GET /api/v1/merchants` | List all merchants | Admin |
| `POST /api/v1/orders`, `GET /api/v1/orders`, `GET /api/v1/orders/{id}` | Create, list (filter by status) or view orders | Token |
| `POST /api/v1/orders/{id}/payments` | Pay for an order | Token |
| `GET /api/v1/payments`, `GET /api/v1/payments/{id}` | List (filter by order and status) or view payments | Token |
| `POST /api/v1/payments/{id}/resolve` | Ask the bank what happened to an `UNKNOWN` payment | Token |
| `POST /api/v1/payments/{id}/refunds` | Refund part or all of a payment | Token |

Every response has the same shape (`data` and `error`), lists are paged, and errors carry a stable
code such as `INVALID_STATE` or `REFUND_EXCEEDS_PAYMENT`.

## Technology

Java 21, Spring Boot 4, Spring MVC, Spring Data JPA (Hibernate), Spring Security with JWT,
PostgreSQL 16, Flyway migrations, `RestClient`, springdoc OpenAPI (Swagger UI), Actuator,
JUnit 5, AssertJ, Mockito, MockMvc, JaCoCo, Docker Compose, GitHub Actions.

## Testing

Over 130 automated test runs (some tests are repeated) use a real PostgreSQL, including
multi-threaded tests for the rules above. The build fails if line coverage drops below 90% (it is about 97%). GitHub Actions
runs the whole build on every push.

## Run it

Needs JDK 21 or newer and Docker Desktop (PostgreSQL listens on port 5433, on your machine only).
The commands below are for PowerShell. On macOS or Linux use `./mvnw` in place of `.\mvnw.cmd`.

Start the database:

```powershell
docker compose up -d --wait
```

Start the app:

```powershell
.\mvnw.cmd spring-boot:run
```

Then open http://localhost:8080/swagger-ui.html and try this:

1. Register a merchant (`POST /api/v1/merchants`, currency `INR`, a password of 8 characters or more).
2. Log in (`POST /api/v1/auth/login`), copy the `accessToken`, and click **Authorize**.
3. Create an order for `5000`, then pay it with an `Idempotency-Key` such as `pay-1`.
4. Send the same payment again and see that you get the same payment back.
5. Refund part of it, then try to refund more than is left.

Run the tests, or the tests plus the coverage report (`target/site/jacoco/index.html`):

```powershell
.\mvnw.cmd test
```

```powershell
.\mvnw.cmd verify
```

### If startup fails with "Unable to establish loopback connection"

This happened on the development machine in one terminal environment. Giving Java a different
folder for its internal sockets fixed it. Create a short folder such as `C:\Temp`, then run:

```powershell
$env:JAVA_TOOL_OPTIONS = "-Djdk.net.unixdomain.tmpdir=C:\Temp"
```

and start the app or the tests again (some tests open real connections). The setting lasts only
for that terminal window. The fix was verified with a different folder, not with `C:\Temp`.

## Configuration

Set these in the same terminal before starting the app.

| Setting | Effect |
|---|---|
| `SPRING_PROFILES_ACTIVE=dev` | Adds `/actuator/metrics` and debug logs |
| `PAYFORGE_BANK_CLIENT_MODE=http` | Calls the simulated bank over HTTP (with timeouts) instead of in-process |
| `PAYFORGE_JWT_SECRET` | Signs access tokens (32 characters or more). Without it a random key is used and tokens stop working on restart. |
| `PAYFORGE_ADMIN_EMAIL`, `PAYFORGE_ADMIN_PASSWORD` | Creates the first admin at startup (password 12 characters or more). There is no way to create an admin through the API. |

Tokens last one hour. Send them as `Authorization: Bearer <token>`.

### Run it in a container

This builds the app image and starts it with PostgreSQL. It uses the `prod` profile, so it needs a
signing secret of 32 characters or more (the app stops with a clear message without one):

```powershell
$env:PAYFORGE_JWT_SECRET = "a-secret-of-32-characters-or-more"
```

```powershell
docker compose --profile app up -d --build --wait
```

Then open http://localhost:8080/swagger-ui.html. Set `PAYFORGE_ADMIN_EMAIL` and
`PAYFORGE_ADMIN_PASSWORD` first to create an admin, and `APP_PORT` to use a port other than 8080.
Stop it with `docker compose --profile app down`. The container runs as a non-root user, and the
tests are not run during the image build (GitHub Actions runs them).

### The `prod` profile

For anything other than your own machine, start with `SPRING_PROFILES_ACTIVE=prod`. This profile
has no built-in defaults, so the app refuses to start unless you set `PAYFORGE_DB_URL`,
`PAYFORGE_DB_USER`, `PAYFORGE_DB_PASSWORD` and `PAYFORGE_JWT_SECRET`.

If the app runs behind a proxy or a hosting platform, also set
`SERVER_FORWARD_HEADERS_STRATEGY=native`, otherwise every visitor appears to come from the
proxy and shares one login limit. Only do this when the proxy is yours or the platform's, because
a visitor could otherwise fake the header.

## Known limits

This is a learning and portfolio project, and these are gaps I know about:

- A job asks the bank about `UNKNOWN` payments and ones stuck in `PROCESSING`, waiting longer after
  each try. After 8 tries it marks the payment `needsReview` and logs a warning; nothing notifies a
  person, and there is no screen or list for these yet. The job runs only while the app is awake.
- The simulated bank remembers charges in memory, so after a restart it cannot answer for older
  payments and they stay `UNKNOWN`.
- There is no logout, password reset or token refresh, and a token stays valid until it expires.
- The login limit is kept in memory, so it resets on restart and is not shared between copies of
  the app.
- It runs as one application, not as separate services, and has no user interface.
- The live demo is on free plans: it sleeps when idle and is slow to wake.

## Documents

- [Requirements](docs/REQUIREMENTS.md) and the rules R1 to R8 that the tests check
- [Design](docs/DESIGN.md)
- [Deploying the demo](docs/DEPLOY.md)
- [Roadmap](docs/ROADMAP.md)
