# Step 2: Web layer (course module 2)

> Step 3 replaced the in-memory storage. `InMemoryMerchantRepository` and its tests no longer
> exist. This page describes the code as it was at step 2.

## What we built
A merchant API: create, view, list, replace, partly update and delete. It validates input and
returns one response shape. Data is **held in memory** and lost on restart. There is **no login**,
so anyone who can reach the app can read or change merchants. Use made-up data and run it locally.

## Review in this order
Paths are under `src/main/java/io/github/shreeharinadig/payforge/`.

| # | File | What to notice |
|---|---|---|
| 1 | `merchant/MerchantController.java` | URLs, HTTP methods, status codes |
| 2 | `merchant/dto/` (3 files) | What goes in and out, validation |
| 3 | `merchant/MerchantService.java` | Business logic, streams, lambdas |
| 4 | `merchant/Merchant.java`, `MerchantRepository.java`, `InMemoryMerchantRepository.java` | Storage and thread safety |
| 5 | `common/validation/` | A custom annotation |
| 6 | `common/error/` | One place for errors |
| 7 | `common/api/` | The response shape and wrapper |
| 8 | Tests in `src/test/java/.../merchant/` | API tests and concurrency tests |

`pom.xml` also gained the validation starter and the web test starter.

## How a request travels
    client -> Tomcat -> DispatcherServlet -> controller -> service -> repository
    client <- JSON  <- ApiResponseWrapper <- controller

The **DispatcherServlet** is the front desk: it picks the controller method for a URL and
HTTP method. Spring turns JSON into a Java record and checks `@Valid` before the method runs.

## Concepts

**Layers.** The controller handles HTTP, the service handles rules, the repository handles
storage. In step 3 we replace the storage. The service depends on the `MerchantRepository`
interface, though the real repository may need changes to the interface (for example, pagination).

**DTO.** An object for data crossing the API boundary. `MerchantRequest` has no `id`, so a
client cannot choose one. `MerchantResponse` decides what is shown.

**PUT and PATCH.**
| | PUT | PATCH |
|---|---|---|
| Meaning here | Replace all editable details | Change only what is sent |
| Missing field | Error | Unchanged |

Here a PATCH `null` also means "unchanged". That is simple, but it cannot express "clear this
field". All current fields are required, so nothing needs clearing.

**Status codes.** 200 OK, 201 created (with a `Location` header), 204 success with no body,
400 invalid request, 404 not found, 405 wrong method, 409 conflict, 500 our fault.

**Validation.** `@NotBlank`, `@Size` and `@Email` are built in. The records trim spaces first.
`@Email` is a loose check: it does not prove the mailbox exists.

**Custom validation.** `@SupportedCurrency` is the label; `SupportedCurrencyValidator` is the
rule. It accepts `null`, so "required" stays a separate decision.

**Exception handling.** The service throws a meaningful exception. `GlobalExceptionHandler`
turns it into a status code. Unexpected errors are logged, and the client sees no internals.

**Response wrapping.** `ResponseBodyAdvice` wraps successful results:

```json
{ "timestamp": "...", "data": { }, "error": null }
```

**Lambdas and streams (lesson 2.9).** In `MerchantService.list`, `filter` keeps matching items
and `toList` collects them. `merchant -> ...` is a lambda. `MerchantResponse::from` is a method
reference. `update(id, current -> ...)` passes the change itself as an argument.

## Thread safety (worth understanding well)
All requests share one repository object. Two problems are possible:
1. **Duplicate signup:** two requests both see the email is free, then both save.
2. **Lost update:** two requests read the same merchant, change different fields, and the
   second save erases the first change.

Each repository method is `synchronized`, and `update` reads, changes and saves inside one call.
Limits: it works within one running app, calls wait for each other, and the email check looks at
every merchant. A database constraint and version checks come later.

## Try it (PowerShell)
Start the app (see the README), then in a second terminal:

```powershell
$body = @{ name = "Chai Corner"; email = "chai@example.com"; settlementCurrency = "INR" } | ConvertTo-Json
```

```powershell
$created = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/v1/merchants -ContentType "application/json" -Body $body
```

```powershell
Invoke-RestMethod -Uri http://localhost:8080/api/v1/merchants | ConvertTo-Json -Depth 5
```

```powershell
Invoke-RestMethod -Method Patch -Uri "http://localhost:8080/api/v1/merchants/$($created.data.id)" -ContentType "application/json" -Body '{"name":"Chai House"}'
```

## Verification (2026-11-27)
- 62 test runs passed. This includes 2 concurrency tests repeated 20 times each (40 runs).
- With `synchronized` temporarily removed, 13 of those 40 runs failed. It was then restored
  and all 62 passed again. Timing tests can vary between runs and cannot prove there is no bug.
- The packaged app was started and called with `curl` (using the README's socket-folder fix):
  create, invalid input, duplicate, PATCH, PUT, filtered list, delete, get-after-delete, health.
- The PowerShell commands above were not run.
- No test deliberately triggers the 500 handler.

## Experiments
1. Remove `@Valid` from `create` and run the tests.
2. Remove `synchronized` from the repository and run `InMemoryMerchantRepositoryTest`.
3. Add `"EUR"` to the validator. What else should change?

Undo each experiment afterwards.

## Interview questions
**`@Controller` or `@RestController`?** `@RestController` adds `@ResponseBody`, so return values
are written to the response body instead of being treated as view names.

**Why not expose entities directly?** It ties the API to storage and can leak or accept fields
by accident.

**Is PUT idempotent?** HTTP defines it so: repeating it leaves the same intended state. POST is
not defined as idempotent. PATCH may or may not be.

**Is a Spring service thread-safe?** Not automatically. One instance serves many threads, so
shared mutable state needs protection.

## Blog idea
"Two people signed up with the same email at the same moment." Show the failing test without
locking, the fix, and why it is not enough once there are several app instances.

## Known limits
No login (rule R8 is not met), no database, no pagination, no API documentation page yet.
Unknown JSON fields were not tested.
