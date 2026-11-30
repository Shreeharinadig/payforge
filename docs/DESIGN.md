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
      common/     errors, money, shared web code

## Data model
| Table | Key columns |
|-------|-------------|
| merchant | id, name, email (unique), settlement_currency, created_at |
| orders | id, merchant_id, amount_minor, currency, status, receipt, version |
| payment | id, order_id, amount_minor, method, status, bank_reference, version |
| refund | id, payment_id, amount_minor, status |
| idempotency_record | merchant_id + idempotency_key (unique), request_hash, response |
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
