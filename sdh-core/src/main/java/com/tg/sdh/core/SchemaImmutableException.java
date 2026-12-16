package com.tg.sdh.core;

/** Thrown when code attempts to modify a PUBLISHED schema (design §4.4). */
public class SchemaImmutableException extends SdhException {

    public SchemaImmutableException(String schemaId, String version) {
        super(
                SdhErrorCode.SCHEMA_IMMUTABLE,
                "Schema %s version %s is PUBLISHED and immutable; register a new version instead."
                        .formatted(schemaId, version));
    }
}
