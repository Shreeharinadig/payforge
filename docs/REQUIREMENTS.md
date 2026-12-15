# PayForge requirements

PayForge is a payment gateway **simulator**. It uses pretend money and test data only.
It never connects to a real bank, and never accepts or stores real card or bank details.

## Who uses it
- **Merchant**: a business that wants to accept payments.
- **Bank (simulated)**: approves, declines or fails to answer.
- **Admin**: operates the platform (from stage 2).

## Stage 1 features
1. Register and view a merchant (no login until stage 2).
2. Create and view orders.
3. Pay for an order through the simulated bank.
4. Refund a captured payment, fully or in several parts.
5. Record every money movement in a ledger.
6. List and filter orders and payments, with pagination.

## Rules that must always hold
| ID | Rule |
|----|------|
| R1 | Money is a whole number of the smallest unit (paise). Never `float` or `double`. |
| R2 | An order is paid successfully at most once. |
| R3 | Total refunds never exceed the captured amount, even for simultaneous requests. |
| R4 | A repeated request with the same idempotency key does not repeat its effect. The same key with different content is rejected. |
| R5 | Every ledger transaction balances: total debits equal total credits. |
| R6 | Ledger entries are never updated or deleted. Corrections are new entries. |
| R7 | If the bank's answer is unknown, the payment is not marked failed or successful by guesswork. |
| R8 | One merchant cannot see another merchant's data (enforced once login exists). |

A rule counts as met only when a test proves it. R1 to R7 now have tests (R1 for amounts in orders, payments and refunds; R2 to R4 also under concurrent requests). R8 has tests for merchants, orders, payments and refunds.
No other rule is implemented yet.

## Not in stage 1
Login, Kafka, Redis, microservices, real payment networks, a frontend.
