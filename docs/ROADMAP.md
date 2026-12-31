# Roadmap

| Stage | Done when |
|---|---|
| 1. Core application | Orders, payments, refunds and ledger work |
| 2. Secure and test | First version basic |
| 3. Reliability | Safe retries, concurrent refunds, settlements |
| 4. Ship it | Containers, then a live demo |
| 5. AI | Read-only merchant assistant |
| 6. Distributed system | Services communicate and recover from failures |
| 7. Kubernetes | Local deployment, then GKE |
| 8. Reactive | Live payment status service |

Tests are written from step 1.

## Stage 1 steps
- [x] 1. Spring basics: project, beans, dependency injection, simulated bank
- [x] 2. Web layer: merchant API, DTOs, validation, errors, response format
- [x] 3. Persistence: PostgreSQL, JPA, Flyway, orders, pagination
- [x] 4. Payments, refunds, ledger, idempotency, relationships, N+1
- [x] 5. Production features: auditing, RestClient, logging, Actuator, Swagger, DevTools

Flyway is added early so the schema is versioned from the start.

## Stage 2 steps
- [x] 6. Login with access tokens; a merchant sees only its own data (R8)
- [x] 7. Admin accounts
- [x] 8. Broader testing, coverage report and automatic test runs on GitHub
- [x] 9. Login rate limit and a required signing secret (prod profile)

## Stage 3 steps
- [x] 12. Resolve an UNKNOWN payment by asking the bank
- [x] 13. Reconciliation job for UNKNOWN and stuck payments
- [x] 14. Backoff, an attempt limit and retried status checks

## Stage 4 steps
- [x] 10. App container (Dockerfile and compose service)
- [x] 11. Live demo on a free host
