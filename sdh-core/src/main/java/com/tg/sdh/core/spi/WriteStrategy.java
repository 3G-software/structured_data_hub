package com.tg.sdh.core.spi;

/**
 * Controls how a {@link RecordWriter} handles duplicate records (same external ID in the same
 * tenant, source system, and hub).
 */
public enum WriteStrategy {

    /**
     * Insert if new, update if changed. This is the default.
     */
    UPSERT,

    /**
     * Insert if new, do nothing if a record with the same key already exists.
     */
    IGNORE,
}
