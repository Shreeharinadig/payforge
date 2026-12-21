# PayForge

[![CI](https://github.com/Shreeharinadig/payforge/actions/workflows/ci.yml/badge.svg)](https://github.com/Shreeharinadig/payforge/actions/workflows/ci.yml)

A payment gateway **simulator** built with Spring Boot. Pretend money and test data only.
It does not connect to real banks and is not for real payments.



## Status

**Stage 1 complete, stage 2 started.** Merchants log in with a password and get an access token (JWT). Simulated bank, merchants, orders, payments, refunds, a double-entry ledger and idempotency keys, stored in PostgreSQL, with auditing, request ids, Actuator and Swagger UI.
A merchant can reach only its own data. It is a simulator: run it only on your own machine.

## Requirements

- JDK 21 or newer (developed on JDK 22, compiled for Java 21)
- Docker Desktop, for PostgreSQL (port 5433 on this machine only)

## Run (PowerShell)

Start the database (needed for the app and the tests):

```powershell
docker compose up -d --wait
```

Run the tests:

```powershell
.\mvnw.cmd test
```

Run the tests and build the coverage report (open `target/site/jacoco/index.html`). The build fails
if line coverage drops below 90%:

```powershell
.\mvnw.cmd verify
```

The same command runs on every push through GitHub Actions (`.github/workflows/ci.yml`), against a
fresh PostgreSQL.

Start the app:

```powershell
.\mvnw.cmd spring-boot:run
```

Then open http://localhost:8080/actuator/health. Expect the status `UP`.
The API can be browsed and tried at http://localhost:8080/swagger-ui.html.

Optional settings, set before starting the app in the same terminal:

| Setting | Effect |
|---|---|
| `$env:SPRING_PROFILES_ACTIVE = "dev"` | Adds `/actuator/metrics` and debug logs |
| `$env:PAYFORGE_BANK_CLIENT_MODE = "http"` | Calls the simulated bank over HTTP instead of in-process |

### If startup fails with "Unable to establish loopback connection"

This happened on the development machine in one terminal environment. Giving Java a different
folder for its internal sockets fixed it. Create a short folder such as `C:\Temp`, then run:

```powershell
$env:JAVA_TOOL_OPTIONS = "-Djdk.net.unixdomain.tmpdir=C:\Temp"
```

and start the app or the tests again (some tests open real connections). The setting lasts only
for that terminal window. The fix was verified with a different folder, not with `C:\Temp`.

## Logging in

Register with `POST /api/v1/merchants` (name, email, settlementCurrency, password), then
`POST /api/v1/auth/login`. Send the token as `Authorization: Bearer <token>`, or paste it into
the **Authorize** button in Swagger UI. Tokens last one hour. Unless `PAYFORGE_JWT_SECRET`
(32 characters or more) is set, they also stop working when the app restarts.

## Admin account

There is no way to create an admin through the API. Set these before starting the app, in the
same terminal, and the first start creates the account (the password needs 12 characters or more):

```powershell
$env:PAYFORGE_ADMIN_EMAIL = "you@example.com"
$env:PAYFORGE_ADMIN_PASSWORD = "a-long-password-here"
```

Log in at `POST /api/v1/admin/auth/login`. An admin can list all merchants, see any merchant's
data and, with the `dev` profile, read `/actuator/metrics`. Changing the password setting later
does not change an existing admin.

## Documents

- [Requirements](docs/REQUIREMENTS.md)
- [Design](docs/DESIGN.md)
- [Roadmap](docs/ROADMAP.md)
