package com.tg.sdh.core.spi;

import java.util.Map;

/**
 * A single raw row produced by a {@link Connector} before any mapping or transformation.
 *
 * @param rowNumber 1-based index of this row in the source file or query result
 * @param fields raw field names and values as parsed from the source
 */
public record SourceRow(int rowNumber, Map<String, Object> fields) {

    public SourceRow {
        if (rowNumber < 1) {
            throw new IllegalArgumentException("rowNumber must be >= 1");
        }
        fields = fields != null ? Map.copyOf(fields) : Map.of();
    }
}
