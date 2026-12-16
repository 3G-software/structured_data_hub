package com.tg.sdh.schema;

/** Lifecycle status of a schema version (design §4.4). */
public enum SchemaStatus {

    /** Editable in place; not yet visible to mappings or validation. */
    DRAFT,

    /** Immutable; the only status usable by mappings and imports. */
    PUBLISHED,

    /** Still immutable and still resolvable, but hidden from new registrations. */
    DEPRECATED,
}
