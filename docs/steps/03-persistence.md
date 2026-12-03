# Step 3: Persistence (course modules 2-3)

## What we built
Merchants now live in **PostgreSQL**, so they survive a restart. We added **orders** (create,
view, list with filters) and **pagination**. There is still **no login**.

## Start it
You need Docker Desktop running.

```powershell
docker compose up -d --wait
```

```powershell
.\mvnw.cmd test
```

Stop the database with `docker compose stop`. The data is kept.
`docker compose down -v` also **deletes** all PayForge data.

## Review in this order
| # | File | What to notice |
|---|---|---|
| 1 | `compose.yaml`, `docker/create-test-database.sql` | Our database on port 5433, plus a test database |
| 2 | `resources/db/migration/` (2 files) | The tables and their constraints |
| 3 | `resources/application.yml` | Connection, `ddl-auto: validate`, `open-in-view: false` |
| 4 | `merchant/Merchant.java`, `MerchantRepository.java` | Entity and Spring Data repository |
| 5 | `merchant/MerchantService.java` | Transactions, dirty checking, constraint errors |
| 6 | `order/` | The same pattern for a new feature, plus filters |
| 7 | `common/api/PageRequests.java`, `PageResponse.java` | Pagination |
| 8 | `common/error/` | Three new conflict cases |
| 9 | Tests, starting with `MerchantConcurrencyTest` | Proof of the database protections |

Java paths are under `src/main/java/io/github/shreeharinadig/payforge/`.

## Concepts

**JPA, Hibernate, Spring Data.** JPA is the standard for mapping objects to tables. Hibernate
implements it and writes the SQL. Spring Data JPA writes the repository for you.

**Entity.** A class mapped to a table. `Merchant` changed from a record to a class, because
Hibernate needs a no-argument constructor and fields it can set. The DTOs stay records.

**Repository.** We wrote only an interface. `findByNameContainingIgnoreCase` is a **derived
query**: Spring builds it from the method name. To see the SQL, set
`logging.level.org.hibernate.SQL: debug`.

**Flyway.** Numbered SQL files, each run once and recorded in the database. Never edit one that
has run; add `V3__...sql`. `ddl-auto: validate` makes Hibernate check the entities against the
tables instead of changing them.

**Transaction.** A group of database work that all succeeds or all fails. `@Transactional` starts
one around a method. By default an unchecked exception rolls it back. It works through a Spring
proxy, so a method calling another method of the same object does not start a new transaction.

**Dirty checking.** `replace` and `patch` never call `save`. Hibernate notices that a loaded
entity changed and sends an `UPDATE`.

**Flush.** Sends pending SQL now, without committing. We flush inside `try` so that a constraint
failure appears where we can turn it into a clear error.

**Pagination.** `?page=0&size=20`, newest first, at most 100 per page. The response has
`items`, `page`, `size`, `totalItems` and `totalPages`. This changed the shape of the merchant
list from step 2. Large page numbers get slower with this kind of paging.

**Filters.** `Specification` objects are query conditions. `OrderService.list` adds only the
filters that were given.

## What replaced `synchronized`
Step 2 protected data inside one app. Now the **database** does it, so the protection no longer
depends on there being only one app. (Running several copies was not tested.)

| Problem | Step 2 | Step 3 |
|---|---|---|
| Two signups with one email | `synchronized` check | `UNIQUE` constraint: one insert fails, we return `409` |
| Two updates overwrite each other | `synchronized update` | `@Version`: the later save fails, we return `409` |

**How `@Version` works.** The update says "change this row only if its version is still 0":

```sql
update merchant set ..., version=1 where id=? and version=0
```

If someone else saved first, no row matches, and Hibernate throws. This is **optimistic locking**.

**A behaviour change:** in step 2 both updates succeeded, one after the other. Now one is
rejected and that client must read again and retry. It protects updates that overlap on the
server. It does not detect a client that read old data long ago, because the API does not ask
clients to send a version.

## Order rules
- `amountMinor` is a `long` (rule R1). `10.5` is rejected. By default it would have been
  accepted as a whole number, so `application.yml` turns that off.
- The database also refuses amounts that are zero or less.
- A merchant with orders cannot be deleted (`409`).
- An order's currency may differ from the merchant's settlement currency. No rule links them yet.
- `receipt` is optional and need not be unique.
- Creating the same order twice makes two orders. Idempotency comes in step 4.

## A problem we hit
The first test run failed with `invalid value for parameter "TimeZone": "Asia/Calcutta"`.
Java reported the machine's zone by that old name and this PostgreSQL image rejected it. The app
now sets UTC in `main`, and `pom.xml` sets UTC for tests. Running a test directly from an IDE
skips both; add `-Duser.timezone=UTC` to its VM options (not tested in an IDE).

## Try it (PowerShell)
```powershell
$m = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/v1/merchants -ContentType "application/json" -Body '{"name":"Chai Corner","email":"chai@example.com","settlementCurrency":"INR"}'
```

```powershell
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/v1/orders -ContentType "application/json" -Body (@{ merchantId = $m.data.id; amountMinor = 49900; currency = "INR"; receipt = "R-1" } | ConvertTo-Json)
```

```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/v1/orders?size=5" | ConvertTo-Json -Depth 5
```

## Verification (2026-12-01)
- 43 test runs passed against PostgreSQL 16. This includes the duplicate signup test, repeated
  10 times.
- With `@Version` temporarily removed, the overlapping update test failed. It was restored and
  all 43 passed again. The unique constraint was not removed to test the signup race.
- The packaged app was run with the README's socket-folder fix and called with `curl`: create
  merchant and order, fractional amount, duplicate email, delete merchant with orders, filtered
  list, oversized page, health. After a restart the order was still there. No `ERROR` log lines.
- Not run: `mvnw spring-boot:run`, the PowerShell examples above, and tests from an IDE.
- No test sends two conflicting updates over HTTP, so the `409 CONCURRENT_UPDATE` response
  itself is untested. The test checks the exception behind it.
- Unexplained: when an update hits the duplicate email constraint, the log also shows
  `current transaction is aborted`. The same `UPDATE` is sent a second time during one flush.
  The response is still the correct `409` and the transaction rolls back. The cause was not found.

## Experiments
1. Remove `@Valid` from `OrderController.create` and run the tests.
2. Set `logging.level.org.hibernate.SQL: debug` and watch which SQL a `PATCH` sends.
3. Add a field to `Merchant` without a migration. What does startup say?

Undo each experiment afterwards.

## Interview questions
**Why is checking "is this email taken?" before inserting not enough?** Two requests can both
pass the check before either inserts. The unique constraint is enforced by the database itself.

**Optimistic or pessimistic locking?** Optimistic detects a conflict when saving and suits rare
conflicts. Pessimistic locks the row first, so others wait.

**Why Flyway instead of `ddl-auto: update`?** Schema changes are reviewed, ordered and repeatable
on every machine.

**What does `open-in-view: false` change?** The persistence context is not kept open while the
web response is produced, so database access has to happen in the service layer.

**Why return your own page object instead of Spring's `Page`?** The API shape stays under our
control.

## Blog idea
"`synchronized` protected my app until I thought about running two of them." Compare step 2 with
the unique constraint and `@Version`.

## Not covered yet from module 3
Projections, entity relationships, cascades and the N+1 problem. Step 4 brings relationships.

## Known limits
No login (rule R8 is not met), no idempotency, no API documentation page. The database password
in `compose.yaml` is a local development value. Tests need the PostgreSQL container running.
