package com.tg.sdh.core;

/**
 * Stable error codes used throughout SDH. Callers branch on the code, never on the exception
 * class, so new codes can be added but existing codes are never renamed or removed.
 */
public enum SdhErrorCode {

    /** A schema matching the requested (tenant, schemaId, version) does not exist. */
    SCHEMA_NOT_FOUND,

    /** A PUBLISHED schema cannot be modified; create a new version instead. */
    SCHEMA_IMMUTABLE,

    /** A mapping definition is structurally invalid or references an unknown field. */
    MAPPING_INVALID,

    /** A registered transform function raised an error during execution. */
    TRANSFORM_FAILED,

    /** One or more fields in a record failed JSON Schema validation. */
    VALIDATION_FAILED,

    /** A schema keyword is not on the SDH allowlist (design §4). */
    SCHEMA_UNSUPPORTED_KEYWORD,

    /** A schema version key (tenant, hubType, schemaId, version) already exists. */
    SCHEMA_DUPLICATE_VERSION,
}
