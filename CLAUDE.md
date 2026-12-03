# PayForge: guidance for Claude Code

Payment gateway simulator. Learning and portfolio project. Read `README.md` and
`docs/ROADMAP.md` for status before starting.

## How we work
- The owner is taking a Coding Shuttle Spring Boot course and wants Claude to write all the code.
  The owner reviews it. Explain and document every step.
- One small roadmap step at a time, then stop for review.
- Each step gets `docs/steps/NN-name.md`: files in review order, concepts in plain language,
  what was verified, experiments, interview questions, a blog idea.
- Write original code. Do not copy course code.
- Never claim something works unless it was run. Record what was not verified.

## Rules
- Pretend money and made-up data only. No real card or bank details.
- Money is `long` minor units.
- See the business rules R1-R8 in `docs/REQUIREMENTS.md`. Each needs a test.
- Constructor injection. Package by feature.
- Commit or push only when the owner asks.

## Commands
- `docker compose up -d --wait` first: the app and tests need PostgreSQL on port 5433.
- `.\mvnw.cmd test`
- `.\mvnw.cmd spring-boot:run`
- Loopback startup error: see README.
- Port 5432 was already in use on 2026-11-26; map our PostgreSQL to another port.
- Docker Desktop was installed but not running on 2026-11-26.
