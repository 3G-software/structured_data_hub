package com.tg.sdh.mapping;

/**
 * Controls how the {@link MappingEngine} handles source columns that have no corresponding
 * {@link FieldMapping} entry.
 */
public enum UnknownColumnPolicy {

    /**
     * Any source column without a mapping entry produces a {@code MAPPING_UNKNOWN_COLUMN} error.
     * The row is not written.
     */
    STRICT,

    /** Unknown source columns are silently ignored. This is the default. */
    LENIENT,
}
