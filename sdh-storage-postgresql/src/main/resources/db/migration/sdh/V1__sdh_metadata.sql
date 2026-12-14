-- SDH core metadata (design 7.3 - 7.8). Owned by Core; history table flyway_history_sdh (D-15).

CREATE SCHEMA IF NOT EXISTS sdh;

-- 7.3 Schema definition. tenant_id NULL = global schema (D-09).
CREATE TABLE sdh.schema_definition (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id     VARCHAR(64),
    hub_type      VARCHAR(64)  NOT NULL,
    schema_id     VARCHAR(128) NOT NULL,
    name          VARCHAR(128) NOT NULL,
    version       VARCHAR(32)  NOT NULL,
    status        VARCHAR(32)  NOT NULL,
    definition    JSONB        NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    published_at  TIMESTAMPTZ
);

CREATE UNIQUE INDEX uk_schema_tenant_version
    ON sdh.schema_definition (tenant_id, hub_type, schema_id, version)
    WHERE tenant_id IS NOT NULL;

CREATE UNIQUE INDEX uk_schema_global_version
    ON sdh.schema_definition (hub_type, schema_id, version)
    WHERE tenant_id IS NULL;

-- 7.4 Connector. Credentials are never stored in config: only credential_ref (design 7.4, section 14).
CREATE TABLE sdh.connector (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       VARCHAR(64)  NOT NULL,
    connector_id    VARCHAR(128) NOT NULL,
    name            VARCHAR(128) NOT NULL,
    connector_type  VARCHAR(32)  NOT NULL,
    config          JSONB,
    credential_ref  VARCHAR(256),
    status          VARCHAR(32)  NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    UNIQUE (tenant_id, connector_id)
);

-- 7.5 Mapping definition, same pair of partial unique indexes as schema_definition (D-09).
CREATE TABLE sdh.mapping_definition (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id           VARCHAR(64),
    mapping_id          VARCHAR(128) NOT NULL,
    name                VARCHAR(128) NOT NULL,
    source_type         VARCHAR(32)  NOT NULL,
    target_hub_type     VARCHAR(64)  NOT NULL,
    target_entity_type  VARCHAR(128) NOT NULL,
    schema_id           VARCHAR(128) NOT NULL,
    schema_version      VARCHAR(32)  NOT NULL,
    version             VARCHAR(32)  NOT NULL,
    status              VARCHAR(32)  NOT NULL,
    definition          JSONB        NOT NULL,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    published_at        TIMESTAMPTZ
);

CREATE UNIQUE INDEX uk_mapping_tenant_version
    ON sdh.mapping_definition (tenant_id, target_hub_type, mapping_id, version)
    WHERE tenant_id IS NOT NULL;

CREATE UNIQUE INDEX uk_mapping_global_version
    ON sdh.mapping_definition (target_hub_type, mapping_id, version)
    WHERE tenant_id IS NULL;

-- 7.6 Import batch. Counts here are a snapshot; the source of truth is raw_record.process_status (D-10).
CREATE TABLE sdh.import_batch (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id        VARCHAR(64)  NOT NULL,
    batch_id         VARCHAR(128) NOT NULL,
    connector_id     VARCHAR(128),
    mapping_id       VARCHAR(128) NOT NULL,
    mapping_version  VARCHAR(32)  NOT NULL,
    schema_id        VARCHAR(128) NOT NULL,
    schema_version   VARCHAR(32)  NOT NULL,
    status           VARCHAR(32)  NOT NULL,
    total_count      INTEGER      NOT NULL DEFAULT 0,
    success_count    INTEGER      NOT NULL DEFAULT 0,
    failed_count     INTEGER      NOT NULL DEFAULT 0,
    skipped_count    INTEGER      NOT NULL DEFAULT 0,
    started_at       TIMESTAMPTZ,
    finished_at      TIMESTAMPTZ,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    UNIQUE (tenant_id, batch_id)
);

-- 7.7 Raw record. Always tenant-scoped (D-11).
CREATE TABLE sdh.raw_record (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       VARCHAR(64)  NOT NULL,
    batch_id        VARCHAR(128) NOT NULL,
    connector_id    VARCHAR(128),
    entity_type     VARCHAR(128) NOT NULL,
    external_id     VARCHAR(256),
    row_number      INTEGER,
    raw_payload     JSONB        NOT NULL,
    process_status  VARCHAR(32)  NOT NULL,
    processed_at    TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_raw_record_tenant_batch ON sdh.raw_record (tenant_id, batch_id);

-- 7.8 Validation error. message must never contain values of x-sdh-sensitive fields.
CREATE TABLE sdh.validation_error (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id      VARCHAR(64)  NOT NULL,
    batch_id       VARCHAR(128) NOT NULL,
    raw_record_id  UUID,
    entity_type    VARCHAR(128),
    field_path     VARCHAR(512),
    error_code     VARCHAR(128) NOT NULL,
    message        TEXT,
    severity       VARCHAR(32)  NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_validation_error_tenant_batch ON sdh.validation_error (tenant_id, batch_id);
