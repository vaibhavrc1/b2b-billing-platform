# 002 — Keycloak `tenant_id` JWT claim for multi-tenant isolation

- **Date:** 2026-12-29
- **Status:** Accepted

## Context
Every API request must carry verified user identity, role, and tenant scope. Relying on client-supplied `X-Tenant-Id` headers or path parameters risks cross-tenant reads whenever a single controller check is missed.

## Options Considered
- **Header-based tenant routing with DB membership lookup:** Keeps tokens smaller, but turns every gateway/service call into a lookup and leaves header-spoofing risk if a service is called directly.
- **Keycloak 26 Organizations feature:** Fits multi-org users well, but introduces extra org-claim nesting and admin API setup beyond a single dev tenant (`tenant-netflix`) and three flat roles.
- **Admin-only `tenant_id` attribute mapped to JWT claims:** Keeps tokens flat (`tenant_id` + `realm_access.roles`) so both `api-gateway` and downstream services enforce isolation with the same claim check.

## Decision
Configure the `billing` realm with public PKCE (`S256`) client `billing-spa` (direct-access grants disabled, `fullScopeAllowed: false` with explicit `scopeMappings`) and declare `tenant_id` in the declarative user profile with `edit: ["admin"]` so users cannot reassign themselves. Map `tenant_id` into access, ID, and userinfo tokens via `oidc-usermodel-attribute-mapper`. Both `api-gateway` and `tenant-service` validate issuer + non-blank `tenant_id`, strip any incoming `X-Tenant-Id` header at the gateway, and scope every repository query to the JWT `tenant_id`. Automated isolation tests add a throwaway `tenant-other` row to verify cross-tenant denial.

## Tradeoffs / Consequences
Each user belongs to one tenant; multi-org switching would require moving to Keycloak Organizations or a token-exchange flow. Tenant or role changes take up to one access-token lifetime (15 minutes) to propagate.
