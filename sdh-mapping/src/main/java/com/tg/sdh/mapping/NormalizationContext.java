package com.tg.sdh.mapping;

import com.tg.sdh.schema.SchemaDefinition;
import java.util.Objects;

/**
 * Carries the schema required by the {@link NormalizationEngine} to coerce field values to their
 * declared types (D-06).
 */
public record NormalizationContext(SchemaDefinition schema) {

    public NormalizationContext {
        Objects.requireNonNull(schema, "schema");
    }
}
