# Roadmap

| Stage | Course modules | Done when |
|---|---|---|
| 1. Core application | 1-4 | Orders, payments, refunds and ledger work |
| 2. Secure and test | 5-7 | First version worth showing recruiters |
| 3. Reliability | 10, 11, 18 | Safe retries, concurrent refunds, settlements |
| 4. Ship it | 15, 8 | Containers, then a live demo |
| 5. AI | 9 | Read-only merchant assistant |
| 6. Distributed system | 12-14 | Services communicate and recover from failures |
| 7. Kubernetes | 16-17 | Local deployment, then GKE |
| 8. Reactive | 19-20 | Live payment status service |

Tests are written from step 1, before module 7.

## Stage 1 steps
- [x] 1. Spring basics: project, beans, dependency injection, simulated bank (module 1)
- [x] 2. Web layer: merchant API, DTOs, validation, errors, response format (module 2)
- [x] 3. Persistence: PostgreSQL, JPA, Flyway, orders, pagination (modules 2-3)
- [ ] 4. Payments, refunds, ledger, idempotency, relationships, N+1 (module 3)
- [ ] 5. Production features: auditing, RestClient, logging, Actuator, Swagger, DevTools (module 4)

Flyway appears early (it is taught in module 8) so the schema is versioned from the start.
