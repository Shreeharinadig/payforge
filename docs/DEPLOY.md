# Deploying the demo

The app runs on [Render](https://render.com/docs/free) (free web service, built from the
`Dockerfile`) and the database on [Neon](https://neon.com/pricing) (free plan). `render.yaml`
describes the service. Use made-up data only: anyone can register on a public demo.

## 1. Database (Neon)

1. Create an account and a project. Choose the **Singapore** region and PostgreSQL 16 (the version
   the tests use).
2. Open the connection details and turn **connection pooling off**, so the database migrations use
   a direct connection.
3. Neon shows `postgresql://USER:PASSWORD@HOST/DATABASE?...`. PayForge needs three values:

| Value | Format |
|---|---|
| `PAYFORGE_DB_URL` | `jdbc:postgresql://HOST/DATABASE?sslmode=require` (no user or password in it) |
| `PAYFORGE_DB_USER` | `USER` |
| `PAYFORGE_DB_PASSWORD` | `PASSWORD` |

## 2. App (Render)

1. Push this repository to GitHub.
2. Create a Render account, choose **New, Blueprint**, and connect the repository.
3. Enter the three database values, and an admin email and password (12 characters or more) that
   you use nowhere else. Render generates the token signing secret.
4. Apply. The first build takes several minutes.

## 3. Check it

Open `https://YOUR-SERVICE.onrender.com/actuator/health` (expect `UP`), then `/swagger-ui.html`.

Then check the login limit, because Render does not document how it passes on the visitor's
address. Run this in PowerShell with your service address. It sends seven wrong logins, each
claiming a different address:

```powershell
1..7 | ForEach-Object { curl.exe -s -o NUL -w "%{http_code} " -X POST https://YOUR-SERVICE.onrender.com/api/v1/auth/login -H "X-Forwarded-For: 198.51.100.$_" -H "Content-Type: application/json" -d '{\"email\":\"nobody@example.com\",\"password\":\"wrong-pass-1\"}' }
```

Expect `401` five times, then `429`. Seven `401`s mean the limit can be bypassed with a fake
address.

## Updating the demo

A push to `master` redeploys once the GitHub checks pass. A push that changes only Markdown files
or anything under `docs/` is skipped (`buildFilter` in `render.yaml`). Manual deploys always run.

## What to expect on the free plan

- The service sleeps after 15 minutes without traffic. Waking it means starting the app again on
  a very small processor. On a development machine limited to the same size this took two to six
  minutes. Open the link a few minutes before showing it to someone.
- Free hours and database usage are limited per month. Check the providers' pages for the current
  terms (read on 2026-12-22).
