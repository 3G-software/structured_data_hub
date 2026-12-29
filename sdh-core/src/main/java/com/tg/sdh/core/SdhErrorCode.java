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

    /** A transform name referenced in a mapping is not registered. */
    TRANSFORM_UNKNOWN,

    /** Parameters declared for a transform do not satisfy the function's contract. */
    TRANSFORM_PARAM_INVALID,

    /** A mapping matching the requested (tenant, mappingId, version) does not exist. */
    MAPPING_NOT_FOUND,

    /** A mapping version key (tenant, mappingId, version) already exists. */
    MAPPING_DUPLICATE_VERSION,

    /** A PUBLISHED or DEPRECATED mapping cannot be modified; create a new version instead. */
    MAPPING_IMMUTABLE,

    /** A source field required by a mapping is absent from the source row. */
    MAPPING_SOURCE_FIELD_MISSING,

    /** A value could not be coerced to the type declared in the target schema. */
    NORMALIZATION_FAILED,

    /** A mapping references a schema version that exists but is not PUBLISHED. */
    MAPPING_SCHEMA_NOT_PUBLISHED,

    /** A mapping writes to a target field that the referenced schema does not declare. */
    MAPPING_TARGET_FIELD_UNKNOWN,

    /** Two field mappings in one mapping definition write the same target field. */
    MAPPING_TARGET_FIELD_DUPLICATE,

    /** The mapping's source key is missing its external id field or source system. */
    MAPPING_SOURCE_KEY_MISSING,

    /** A source column with no field mapping was found under the STRICT policy. */
    MAPPING_UNKNOWN_COLUMN,
}
