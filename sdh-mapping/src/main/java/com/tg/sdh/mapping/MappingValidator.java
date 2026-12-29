package com.tg.sdh.mapping;

import com.tg.sdh.core.SdhErrorCode;
import com.tg.sdh.core.SdhException;
import com.tg.sdh.schema.SchemaDefinition;
import com.tg.sdh.schema.SchemaRegistry;
import com.tg.sdh.schema.SchemaStatus;
import java.util.HashSet;
import java.util.Set;
import tools.jackson.databind.JsonNode;

/**
 * Validates a {@link MappingDefinition} at registration time (M2-04). Each check throws a
 * {@link SdhException} with a distinct {@link SdhErrorCode} on the first violation it finds.
 *
 * <p>Checks in order:
 * <ol>
 *   <li>Source key external id field is set (enforced by {@link SourceKey}, but re-verified here
 *       for clarity).</li>
 *   <li>Referenced schema version exists ({@code SCHEMA_NOT_FOUND}).</li>
 *   <li>Referenced schema is PUBLISHED ({@code MAPPING_SCHEMA_NOT_PUBLISHED}).</li>
 *   <li>Every {@code targetField} exists in the schema's {@code properties}
 *       ({@code MAPPING_TARGET_FIELD_UNKNOWN}).</li>
 *   <li>No two field mappings write the same {@code targetField}
 *       ({@code MAPPING_TARGET_FIELD_DUPLICATE}).</li>
 *   <li>Every referenced transform name is registered ({@code TRANSFORM_UNKNOWN}).</li>
 *   <li>Every transform's parameters are valid ({@code TRANSFORM_PARAM_INVALID}).</li>
 * </ol>
 */
public final class MappingValidator {

    private final SchemaRegistry schemaRegistry;
    private final TransformFunctionRegistry transformRegistry;

    public MappingValidator(SchemaRegistry schemaRegistry, TransformFunctionRegistry transformRegistry) {
        this.schemaRegistry = schemaRegistry;
        this.transformRegistry = transformRegistry;
    }

    /**
     * Validates {@code definition}. Throws a {@link SdhException} describing the first violation
     * encountered.
     */
    public void validate(MappingDefinition definition) {
        checkSourceKey(definition);
        SchemaDefinition schema = resolveSchema(definition);
        checkAllTargetFieldsExist(definition, schema);
        checkNoDuplicateTargetFields(definition);
        checkTransforms(definition);
    }

    // ── checks ────────────────────────────────────────────────────────────────

    private static void checkSourceKey(MappingDefinition def) {
        // SourceKey constructor already rejects blank values; this defensive check
        // guards against a restore() path that bypassed the constructor.
        SourceKey sk = def.sourceKey();
        if (sk == null || sk.externalIdField() == null || sk.externalIdField().isBlank()) {
            throw new SdhException(
                    SdhErrorCode.MAPPING_SOURCE_KEY_MISSING,
                    "Mapping '%s' has no externalIdField in its sourceKey".formatted(def.mappingId()));
        }
    }

    private SchemaDefinition resolveSchema(MappingDefinition def) {
        SchemaDefinition schema =
                schemaRegistry.getSchema(def.tenantId(), def.targetHubType(), def.schemaId(), def.schemaVersion());
        if (schema == null) {
            throw new SdhException(
                    SdhErrorCode.SCHEMA_NOT_FOUND,
                    "Schema not found: %s/%s version %s"
                            .formatted(def.targetHubType(), def.schemaId(), def.schemaVersion()));
        }
        if (schema.status() != SchemaStatus.PUBLISHED) {
            throw new SdhException(
                    SdhErrorCode.MAPPING_SCHEMA_NOT_PUBLISHED,
                    "Mapping references schema %s/%s which is %s, not PUBLISHED"
                            .formatted(def.schemaId(), def.schemaVersion(), schema.status()));
        }
        return schema;
    }

    private static void checkAllTargetFieldsExist(MappingDefinition def, SchemaDefinition schema) {
        JsonNode properties = schema.definition().path("properties");
        for (FieldMapping fm : def.mappings()) {
            if (!properties.has(fm.targetField())) {
                throw new SdhException(
                        SdhErrorCode.MAPPING_TARGET_FIELD_UNKNOWN,
                        "Target field '%s' does not exist in schema %s/%s"
                                .formatted(fm.targetField(), def.schemaId(), def.schemaVersion()));
            }
        }
    }

    private static void checkNoDuplicateTargetFields(MappingDefinition def) {
        Set<String> seen = new HashSet<>();
        for (FieldMapping fm : def.mappings()) {
            if (!seen.add(fm.targetField())) {
                throw new SdhException(
                        SdhErrorCode.MAPPING_TARGET_FIELD_DUPLICATE,
                        "Target field '%s' is written by more than one field mapping in '%s'"
                                .formatted(fm.targetField(), def.mappingId()));
            }
        }
    }

    private void checkTransforms(MappingDefinition def) {
        for (FieldMapping fm : def.mappings()) {
            if (fm.transform() == null) {
                continue;
            }
            // throws TRANSFORM_UNKNOWN when not registered
            transformRegistry.get(fm.transform());
            // throws TRANSFORM_PARAM_INVALID when params are invalid
            transformRegistry.validateParams(fm.transform(), fm.parameters());
        }
    }
}
