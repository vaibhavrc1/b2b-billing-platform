CREATE TABLE tenants (
    id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    plan_tier VARCHAR(32) NOT NULL CHECK (plan_tier IN ('FREE', 'PRO', 'ENTERPRISE')),
    status VARCHAR(32) NOT NULL CHECK (status IN ('ACTIVE', 'SUSPENDED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE tenant_members (
    id UUID PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants (id),
    user_subject VARCHAR(128),
    email VARCHAR(255) NOT NULL,
    display_name VARCHAR(120) NOT NULL,
    role VARCHAR(32) NOT NULL CHECK (role IN ('ORG_ADMIN', 'BILLING_MANAGER', 'MEMBER')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_tenant_members_tenant_email UNIQUE (tenant_id, email)
);

CREATE UNIQUE INDEX uq_tenant_members_tenant_subject
    ON tenant_members (tenant_id, user_subject)
    WHERE user_subject IS NOT NULL;

CREATE INDEX idx_tenant_members_tenant_created
    ON tenant_members (tenant_id, created_at);
