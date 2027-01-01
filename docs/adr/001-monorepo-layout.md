# 001 — Single monorepo for services and Angular frontend

- **Date:** 2026-12-29
- **Status:** Accepted

## Context
This platform has five Spring Boot services, an API gateway, an Angular app, and shared local infra. Splitting across 6–7 repositories slows down a solo build whenever Kafka event contracts, compose config, or cross-service Saga steps change.

## Options Considered
- **Polyrepo (one repo per service):** Mirrors large org team boundaries, but duplicates compose setup and docs and turns contract changes into multi-repo updates.
- **Monorepo (single repo):** Keeps `docker-compose.yml`, ADRs, and atomic cross-service commits in one place.

## Decision
Use one monorepo (`b2b-billing-platform`) with isolated Maven builds per service under `services/` and a standalone Angular workspace under `frontend/`.

## Tradeoffs / Consequences
History is shared, so commits prefix the affected component (e.g. `tenant-service: enforce jwt tenant claim`). No shared JPA/domain jars across services—keep boundaries strict as if they lived in separate repos.
