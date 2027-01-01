# b2b-billing-platform

Simulated demo data — not affiliated with Netflix.

Multi-tenant B2B subscription, billing, and prepaid usage-credit platform built with Java 17, Spring Boot 4.2, Spring Cloud 2026.0, Kafka, Redis, Keycloak, PostgreSQL, and Angular 21 LTS.

Built to practice distributed-systems mechanics end-to-end—idempotency, transactional outbox, saga compensation, event-sourced ledgers, tenant isolation, and concurrency control—without tax, seat, or proration math getting in the way. Product behavior and USD-cent pricing live in `plan_db` rather than application code.

## Services

- `api-gateway` — reactive Spring Cloud Gateway (JWT edge validation, header stripping, Redis rate limiting)
- `tenant-service` — organizations, roles, active plan tier and status
- `plan-service` — data-driven catalog (`products`, `plans`) with Redis cache-aside
- `subscription-service` — lifecycle state machine, upgrade saga, transactional outbox, idempotency
- `ledger-service` — append-only event store, read projections, replay, prepaid usage credits
- `notification-service` — Kafka consumers, DLT handling, reactive SSE feed
- `frontend` — Angular 21 LTS SPA with Keycloak PKCE login

## Local Run (Windows PowerShell First)

Install Docker Desktop for Windows once (`winget install Docker.DockerDesktop`) so `docker compose` and Testcontainers work directly from PowerShell.

```powershell
Copy-Item .env.example .env

# Phase 1: PostgreSQL 18 + Keycloak 26.8.4
docker compose up -d

# Phase 2: add Redis 8
docker compose --profile phase2 up -d

# Phase 3+: add Kafka 4.4.0 (KRaft)
docker compose --profile phase3 up -d
```

Start services with the `local` profile to load dev seed data (`db/seed/dev/R__dev_seed.sql`, `ON CONFLICT DO NOTHING`):

```powershell
# tenant-service (:8082)
cd services\tenant-service
$env:SPRING_PROFILES_ACTIVE = "local"
.\mvnw.cmd spring-boot:run

# api-gateway (:8080)
cd services\api-gateway
.\mvnw.cmd spring-boot:run

# Angular 21 frontend (:4200) — use npm.cmd on PowerShell
cd frontend
npm.cmd start
```

Tests:

```powershell
cd services\tenant-service; .\mvnw.cmd test
cd services\api-gateway;    .\mvnw.cmd test
cd frontend;                npm.cmd test -- --watch=false
```

Demo logins (`tenant-netflix`, password `dev-password` in `infra/keycloak/billing-realm.json`):
- `admin@netflix.test` (`ORG_ADMIN`)
- `finance@netflix.test` (`BILLING_MANAGER`)
- `dev@netflix.test` (`MEMBER`)

### Running via WSL Ubuntu (Optional)

If you want to run Docker/Testcontainers inside WSL instead of Docker Desktop (avoid running both daemons at once on ports `5432` / `8180`):

```bash
docker compose up -d
cd services/tenant-service && ./mvnw test
SPRING_PROFILES_ACTIVE=local ./mvnw spring-boot:run
```

See `docs/PHASE-TRACKER.md` for current progress and `docs/adr/` for design tradeoffs.
