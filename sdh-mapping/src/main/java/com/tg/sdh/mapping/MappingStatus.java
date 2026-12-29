package com.tg.sdh.mapping;

/** Lifecycle status of a {@link MappingDefinition} (design §5.5). */
public enum MappingStatus {

    /** Editable; not yet usable for production imports. */
    DRAFT,

    /** Immutable; can be used for imports and must be retained for lineage. */
    PUBLISHED,

    /** Retired; retained for lineage but no longer accepted for new imports. */
    DEPRECATED,
}
