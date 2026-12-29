package com.tg.sdh.mapping;

import com.tg.sdh.core.SdhErrorCode;
import com.tg.sdh.core.SdhException;
import com.tg.sdh.core.spi.TransformFunction;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Default {@link MappingEngine} implementation. Stateless and thread-safe; one instance may be
 * shared across all requests.
 *
 * <p>Processing order:
 * <ol>
 *   <li>When {@link UnknownColumnPolicy#STRICT}, add an error for every source column that has no
 *       {@link FieldMapping}.</li>
 *   <li>For each {@link FieldMapping}: get the source value, apply the transform, put the result
 *       in the payload. Missing required fields and transform failures are collected as errors.</li>
 *   <li>Extract the external id from the source key field.</li>
 * </ol>
 *
 * <p>All per-row data errors are collected; none cause an exception.
 */
public final class DefaultMappingEngine implements MappingEngine {

    private final TransformFunctionRegistry transformRegistry;

    public DefaultMappingEngine(TransformFunctionRegistry transformRegistry) {
        this.transformRegistry = transformRegistry;
    }

    @Override
    public MappingResult map(Map<String, Object> source, MappingDefinition definition) {
        Map<String, Object> payload = new LinkedHashMap<>();
        List<MappingResult.Error> errors = new ArrayList<>();

        // ── 1. unknown-column check ───────────────────────────────────────────
        if (definition.unknownColumns() == UnknownColumnPolicy.STRICT) {
            Set<String> knownSourceFields = new HashSet<>();
            for (FieldMapping fm : definition.mappings()) {
                knownSourceFields.add(fm.sourceField());
            }
            // Also exclude the external id field (sourceKey)
            knownSourceFields.add(definition.sourceKey().externalIdField());
            for (String col : source.keySet()) {
                if (!knownSourceFields.contains(col)) {
                    errors.add(new MappingResult.Error(
                            "/" + col,
                            SdhErrorCode.MAPPING_UNKNOWN_COLUMN,
                            "Unknown source column '%s' (STRICT policy)".formatted(col)));
                }
            }
        }

        // ── 2. field mappings ─────────────────────────────────────────────────
        for (FieldMapping fm : definition.mappings()) {
            Object rawValue = source.get(fm.sourceField());
            if (rawValue == null && fm.required()) {
                errors.add(new MappingResult.Error(
                        "/" + fm.sourceField(),
                        SdhErrorCode.MAPPING_SOURCE_FIELD_MISSING,
                        "Required source field '%s' is absent or null".formatted(fm.sourceField())));
                continue;
            }
            Object mapped = applyTransform(fm, rawValue, errors);
            payload.put(fm.targetField(), mapped);
        }

        // ── 3. external id ────────────────────────────────────────────────────
        String externalId = null;
        Object rawId = source.get(definition.sourceKey().externalIdField());
        if (rawId != null) {
            externalId = rawId.toString();
        }

        return new MappingResult(payload, externalId, errors);
    }

    private Object applyTransform(FieldMapping fm, Object rawValue, List<MappingResult.Error> errors) {
        if (fm.transform() == null) {
            return rawValue;
        }
        try {
            TransformFunction fn = transformRegistry.get(fm.transform());
            Map<String, Object> params = fm.parameters() != null ? fm.parameters() : Map.of();
            return fn.apply(rawValue, params);
        } catch (SdhException e) {
            errors.add(new MappingResult.Error(
                    "/" + fm.sourceField(),
                    SdhErrorCode.TRANSFORM_FAILED,
                    "Transform '%s' on field '%s' failed: %s"
                            .formatted(fm.transform(), fm.sourceField(), e.getMessage())));
            return rawValue;
        }
    }
}
