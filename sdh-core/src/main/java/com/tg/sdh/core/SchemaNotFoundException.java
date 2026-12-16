package com.tg.sdh.core;

/** Thrown when a schema lookup by (tenant, hubType, schemaId, version) matches nothing. */
public class SchemaNotFoundException extends SdhException {

    public SchemaNotFoundException(String tenantId, String hubType, String schemaId, String version) {
        super(
                SdhErrorCode.SCHEMA_NOT_FOUND,
                "Schema not found: tenant=%s hub=%s schemaId=%s version=%s"
                        .formatted(tenantId, hubType, schemaId, version));
    }
}
