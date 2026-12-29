package com.tg.sdh.mapping;

import java.util.Objects;

/**
 * Identifies the source of the external record ID, used for idempotency (D-02, D-03).
 *
 * @param externalIdField the source column name whose value becomes the external ID on the Hub
 *                        table row
 * @param sourceSystem    the logical name of the originating system (e.g. {@code "CRM_A"}),
 *                        stored in {@code source_system} on the Hub table
 */
public record SourceKey(String externalIdField, String sourceSystem) {

    public SourceKey {
        Objects.requireNonNull(externalIdField, "externalIdField");
        Objects.requireNonNull(sourceSystem, "sourceSystem");
        if (externalIdField.isBlank()) {
            throw new IllegalArgumentException("externalIdField must not be blank");
        }
        if (sourceSystem.isBlank()) {
            throw new IllegalArgumentException("sourceSystem must not be blank");
        }
    }
}
