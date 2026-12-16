package com.tg.sdh.core.spi;

import com.tg.sdh.core.UniversalRecord;

/**
 * SPI for persisting a {@link UniversalRecord} as a hub-specific domain entity.
 *
 * <p>Each hub module provides exactly one implementation scoped to its entity type (e.g. the CRM
 * hub provides a {@code CustomerWriter} for {@code entityType == "CUSTOMER"}).
 */
public interface RecordWriter {

    /**
     * Persists the record according to the given strategy.
     *
     * @param record   fully mapped and validated record
     * @param strategy whether to upsert or ignore existing records
     * @return the outcome of the write operation
     */
    WriteResult write(UniversalRecord record, WriteStrategy strategy);

    /**
     * Returns the entity type this writer handles (e.g. {@code "CUSTOMER"}).
     *
     * <p>The pipeline selects the appropriate writer by matching this value against
     * {@link UniversalRecord#entityType()}.
     */
    String entityType();
}
