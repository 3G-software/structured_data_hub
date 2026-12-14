-- CRM Hub (design 7.9). Owned by the CRM Hub; history table flyway_history_crm (D-15).

CREATE SCHEMA IF NOT EXISTS crm;

CREATE TABLE crm.customer (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id        VARCHAR(64)  NOT NULL,

    name             VARCHAR(256) NOT NULL,
    phone            VARCHAR(64),
    -- D-05: replaces the design's "industry"; values such as 企业 / 个人
    customer_type    VARCHAR(128),
    customer_level   VARCHAR(32),
    owner_id         VARCHAR(128),
    owner_name       VARCHAR(128),
    department_id    VARCHAR(128),

    classification   VARCHAR(32)  NOT NULL DEFAULT 'INTERNAL',

    source_system    VARCHAR(128),
    external_id      VARCHAR(256),

    -- extension fields only; core fields stay as real columns
    attributes       JSONB        NOT NULL DEFAULT '{}'::jsonb,

    schema_version   VARCHAR(32)  NOT NULL,
    version          BIGINT       NOT NULL DEFAULT 1,

    created_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- D-03: idempotency key is tenant_id + source_system + external_id
CREATE UNIQUE INDEX uk_customer_source
    ON crm.customer (tenant_id, source_system, external_id)
    WHERE source_system IS NOT NULL
      AND external_id IS NOT NULL;

CREATE INDEX idx_customer_tenant_name  ON crm.customer (tenant_id, name);
CREATE INDEX idx_customer_tenant_owner ON crm.customer (tenant_id, owner_id);
CREATE INDEX idx_customer_attributes   ON crm.customer USING GIN (attributes);
