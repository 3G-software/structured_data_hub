package com.tg.sdh.core.spi;

/** Outcome returned by {@link RecordWriter#write}. */
public enum WriteResult {

    /** A new domain entity was persisted. */
    CREATED,

    /** An existing domain entity was updated in place. */
    UPDATED,

    /** The record was silently skipped (e.g. already up-to-date under IGNORE strategy). */
    IGNORED,

    /** Persistence failed; the pipeline should log and continue or abort per batch policy. */
    FAILED,
}
