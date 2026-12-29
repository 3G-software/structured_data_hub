package com.tg.sdh.mapping;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;

/**
 * Maps a single source field to a target field, with an optional transform and parameters
 * (design §5.2).
 *
 * @param sourceField the column name in the source row
 * @param targetField the property name in the target schema
 * @param required    when true the mapping engine reports an error if the source field is absent
 *                    or null; when false the row mapping continues
 * @param transform   name of the registered {@link com.tg.sdh.core.spi.TransformFunction}; null
 *                    means copy the value as-is
 * @param parameters  function-specific parameters; never null (empty when unused)
 */
public record FieldMapping(
        String sourceField, String targetField, boolean required, String transform, Map<String, Object> parameters) {

    public FieldMapping {
        Objects.requireNonNull(sourceField, "sourceField");
        Objects.requireNonNull(targetField, "targetField");
        parameters = parameters != null ? Map.copyOf(parameters) : Collections.emptyMap();
    }

    /** Convenience constructor for mappings that need no transform and no parameters. */
    public static FieldMapping simple(String sourceField, String targetField, boolean required) {
        return new FieldMapping(sourceField, targetField, required, null, Collections.emptyMap());
    }
}
