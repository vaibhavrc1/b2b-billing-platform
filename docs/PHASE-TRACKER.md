# Phase Tracker

Update at the end of each phase before pausing for review.
All services follow the no-hardcoding rule: schema in `db/migration/V1__...sql`, dev seed data in `db/seed/dev/R__dev_seed.sql` (`local` profile only), server-side USD-cent price lookups (`long amountCents`), no tax/seat/proration math.

## Phase 1 — AuthN/AuthZ, Tenant Isolation & Edge
- [x] Verify Postgres 18 + Keycloak 26.8.4 start cleanly via `docker compose up -d`
- [x] Add Keycloak `billing` realm import JSON (`tenant-netflix`, 3 demo users, 3 roles, `tenant_id` claim)
- [x] Build `api-gateway` (WebFlux, JWT validation, strip `X-Tenant-Id`, route to `tenant-service`)
- [x] Build `tenant-service` (Java 17, Flyway schema vs `local`-only `R__dev_seed.sql`, org/member endpoints, strict JWT `tenant_id` scoping)
- [x] Build Angular 21 LTS PKCE login, HTTP auth interceptor, role guards, plain tenant screen + demo disclaimer
- [x] Integration test verifying caller token cannot read throwaway `tenant-other` data
- [x] Write `docs/adr/002-keycloak-multi-tenant-claims.md`

## Phase 2 — Plan Catalog, Redis Cache & Resilience
- [ ] Build `plan-service` with `products(code, name, description, supports_credits, credit_unit_label, credit_pack_size, credit_pack_price_cents)` and `plans(id, product_code, tier, monthly_price_cents, active)`
- [ ] Add `plan-service` dev seed (`db/seed/dev/R__dev_seed.sql`: `postman`, `github`, `jira`, `twilio` in USD cents, `ON CONFLICT DO NOTHING`)
- [ ] Add `GET/POST /api/catalog/products` (`POST` restricted to `ORG_ADMIN`) with Redis cache-aside and eviction
- [ ] Add tier-based Redis rate limiting at `api-gateway`
- [ ] Add circuit breaker + retry + concurrency limit on remote call + Chaos latency toggle
- [ ] Write `docs/adr/003-resilience-and-caching-strategy.md`

## Phase 3 — Kafka KRaft, Outbox & Idempotency
- [ ] Start Kafka 4.4.0 (`docker compose --profile phase3 up -d`)
- [ ] Add `POST /api/subscriptions` (`ORG_ADMIN` / `BILLING_MANAGER`) with server-side price lookup from `plan-service`
- [ ] Add transactional outbox table + relay in `subscription-service`
- [ ] Enforce `Idempotency-Key` header end-to-end (Angular interceptor + DB uniqueness)
- [ ] Test duplicate request retry returns original result without double write
- [ ] Write `docs/adr/004-transactional-outbox-and-idempotency.md`

## Phase 4 — Plan Upgrade Saga
- [ ] Happy path: upgrade -> payment capture -> entitlement update -> activated
- [ ] Failure path: forced payment failure -> rollback/restore previous plan
- [ ] Expose admin Chaos payment failure toggle in Angular
- [ ] Write `docs/adr/005-saga-coordination-choice.md`

## Phase 5 — Event-Sourced Ledger & Credit Contention
- [ ] Append-only `event_store` with unique `(aggregate_id, version)` constraint
- [ ] Read-model balance projection + admin replay endpoint
- [ ] Add `POST /api/ledger/credits/purchase` (`ORG_ADMIN` / `BILLING_MANAGER`, server-side pack lookup for `supports_credits = true`)
- [ ] Prepaid usage credit debit endpoint (`MEMBER`-callable) + concurrency test (`@Version` vs Redis atomic)
- [ ] Write `docs/adr/006-event-sourcing-and-credit-locking.md`

## Phase 6 — Notifications (SSE/DLT), Tracing & Hardening
- [ ] Build reactive `notification-service` with Kafka consumer, retry + DLT, SSE endpoint
- [ ] Render live subscription/payment updates in Angular
- [ ] Wire OpenTelemetry trace propagation across gateway, REST, and Kafka
- [ ] Confirm Testcontainers suite passes end-to-end
- [ ] Write `docs/adr/007-observability-and-dlt-handling.md`
