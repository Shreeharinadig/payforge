# Design (stage 1)

This is the plan. It will change as we build; the code is the source of truth.

## Shape
One Spring Boot application, organised by feature. Each feature owns its controller,
service, repository and entities. This keeps a later split into services possible.

    io.github.shreeharinadig.payforge
      bank/       simulated bank          (step 1)
      merchant/   merchants
      order/      orders
      payment/    payments and refunds
      ledger/     double-entry ledger
      common/     errors, auditing, idempotency, shared web code

## Data model
| Table | Key columns |
|-------|-------------|
| merchant | id, name, email (unique), settlement_currency, created_at |
| orders | id, merchant_id, amount_minor, currency, status (CREATED, PAID), receipt, version |
| payment | id, order_id, amount_minor, currency, method, status (PROCESSING, CAPTURED, FAILED, UNKNOWN), bank_reference, created_at, version |
| refund | id, payment_id, amount_minor, created_at (never changes, so no status) |
| idempotency_record | merchant_id + idempotency_key (unique), request_hash, resource_id (the payment or refund it created) |
| ledger_transaction, ledger_entry | one balanced transaction per captured payment or refund; rows cannot be updated or deleted |
| ledger_transaction | id, type, reference_id (unique per type) |
| ledger_entry | id, transaction_id, account, direction, amount_minor |

## APIs
| Method and path | Purpose |
|---|---|
| POST /api/v1/merchants | Register a merchant |
| GET /api/v1/merchants, /merchants/{id} | List (filter by name) or view merchants |
| PUT, PATCH, DELETE /api/v1/merchants/{id} | Replace, partly update or delete |
| POST /api/v1/orders | Create an order |
| GET /api/v1/orders, /orders/{id} | List or view orders |
| POST /api/v1/orders/{id}/payments | Pay for an order |
| GET /api/v1/payments/{id} | View a payment |
| POST /api/v1/payments/{id}/refunds | Refund some or all of it |

Merchant, order and payment rows also have `updated_at`, filled by Spring Data auditing.

## Bank connection
By default the bank is called in-process. With `payforge.bank-client.mode=http`, PayForge calls it
over HTTP with `RestClient` (2 s to connect, 3 s to answer, no retries). The simulated bank's
endpoint lives in the same application. Any failure is recorded as UNKNOWN.

## Security
Every endpoint needs a JWT (signed with HS256, valid one hour) except registering, logging in,
health, info, the API docs and the simulated bank. Passwords are stored as BCrypt hashes in
`merchant_credential`. Spring Security decides who is logged in; the services decide whose data
it is, and answer "not found" for someone else's. Listing all merchants and metrics need the
ADMIN role. Wrong-password attempts are limited per email and address, and per address (HTTP 429),
for both logins. The `prod` profile has no defaults and needs a fixed signing secret. Admins live in `admin_account`, are created at startup from settings, and log in at
`/api/v1/admin/auth/login`.

## Payment states (first version)
    CREATED -> PROCESSING -> CAPTURED
                          -> FAILED
                          -> UNKNOWN -> CAPTURED or FAILED (after checking with the bank)

Refund progress is calculated from refund records, so several partial refunds are possible.

## Decisions
| Decision | Why | Trade-off |
|---|---|---|
| One application first | Easier to learn, test and run | Services come later |
| PostgreSQL | One database for data and, later, AI vector search | MySQL would also work for the core data |
| Money as `long` paise | Exact arithmetic | Must convert for display |
| Bank behind an interface | Replaceable, and failures can be simulated | One extra type |

## Resolving an UNKNOWN payment

`POST /payments/{id}/resolve` asks the bank for the status of the charge (a read, never a new
charge), with no database lock held. The payment row is then locked and checked again before the
answer is saved, so ledger entries are written once. No answer leaves the payment UNKNOWN.

A scheduled job does the same for unfinished payments older than a minute, least recently checked
first. The first answer, a resolve and the job all record through one locked method, so whichever
comes second changes nothing.

The wait between checks of one payment doubles (1, 2, 4 minutes, up to an hour). After 8 checks
the payment is marked `needsReview` and left alone. Over HTTP a status check is tried three times,
because it only reads; a charge is never retried.
