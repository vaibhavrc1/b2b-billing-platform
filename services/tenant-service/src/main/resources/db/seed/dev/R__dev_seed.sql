-- Local dev seed only (loaded under the Spring 'local' profile).
INSERT INTO tenants (id, name, plan_tier, status)
VALUES ('tenant-netflix', 'Netflix', 'PRO', 'ACTIVE')
ON CONFLICT (id) DO NOTHING;

-- user_subject matches the deterministic IDs in infra/keycloak/billing-realm.json
INSERT INTO tenant_members (id, tenant_id, user_subject, email, display_name, role)
VALUES
    ('11111111-1111-4111-8111-111111111101', 'tenant-netflix', '11111111-1111-4111-8111-111111111101', 'admin@netflix.test', 'Admin User', 'ORG_ADMIN'),
    ('11111111-1111-4111-8111-111111111102', 'tenant-netflix', '11111111-1111-4111-8111-111111111102', 'finance@netflix.test', 'Finance Manager', 'BILLING_MANAGER'),
    ('11111111-1111-4111-8111-111111111103', 'tenant-netflix', '11111111-1111-4111-8111-111111111103', 'dev@netflix.test', 'Developer User', 'MEMBER')
ON CONFLICT DO NOTHING;
