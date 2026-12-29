package com.tg.sdh.mapping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tg.sdh.core.SdhErrorCode;
import com.tg.sdh.core.SdhException;
import com.tg.sdh.core.spi.WriteStrategy;
import com.tg.sdh.schema.SchemaDefinition;
import com.tg.sdh.schema.SchemaRegistry;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class MappingValidatorTest {

    private static final Path TESTDATA = Path.of("../testdata");
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TransformFunctionRegistry TRANSFORMS = BuiltInTransformFunctions.registry();

    private static SchemaDefinition publishedSchema;

    @BeforeAll
    static void loadSchema() throws Exception {
        JsonNode definition =
                MAPPER.readTree(TESTDATA.resolve("schemas/crm-customer-v1.json").toFile());
        publishedSchema = SchemaDefinition.draft(null, "CRM", "crm.customer", "CRM Customer", "1.0.0", definition)
                .publish(Instant.now());
    }

    // ── SCHEMA_NOT_FOUND ──────────────────────────────────────────────────────

    @Test
    void throwsSchemaNotFoundWhenSchemaAbsent() {
        MappingValidator validator = new MappingValidator(schemaReturning(null), TRANSFORMS);

        assertThatThrownBy(() -> validator.validate(minimalDraft()))
                .isInstanceOf(SdhException.class)
                .satisfies(
                        ex -> assertThat(((SdhException) ex).getErrorCode()).isEqualTo(SdhErrorCode.SCHEMA_NOT_FOUND));
    }

    // ── MAPPING_SCHEMA_NOT_PUBLISHED ──────────────────────────────────────────

    @Test
    void throwsSchemaNotPublishedWhenSchemaDraft() {
        JsonNode def = publishedSchema.definition();
        SchemaDefinition draftSchema =
                SchemaDefinition.draft(null, "CRM", "crm.customer", "CRM Customer", "1.0.0", def);
        MappingValidator validator = new MappingValidator(schemaReturning(draftSchema), TRANSFORMS);

        assertThatThrownBy(() -> validator.validate(minimalDraft()))
                .isInstanceOf(SdhException.class)
                .satisfies(ex -> assertThat(((SdhException) ex).getErrorCode())
                        .isEqualTo(SdhErrorCode.MAPPING_SCHEMA_NOT_PUBLISHED));
    }

    // ── MAPPING_TARGET_FIELD_UNKNOWN ──────────────────────────────────────────

    @Test
    void throwsTargetFieldUnknownForNonexistentField() {
        MappingValidator validator = new MappingValidator(schemaReturning(publishedSchema), TRANSFORMS);

        MappingDefinition def = MappingDefinition.draft(
                null,
                "test",
                "Test",
                "EXCEL",
                new SourceKey("ext_id", "SRC"),
                "CRM",
                "customer",
                "crm.customer",
                "1.0.0",
                "1.0.0",
                WriteStrategy.UPSERT,
                UnknownColumnPolicy.LENIENT,
                List.of(new FieldMapping("src", "nonExistentField", false, "TRIM", Map.of())));

        assertThatThrownBy(() -> validator.validate(def))
                .isInstanceOf(SdhException.class)
                .satisfies(ex -> assertThat(((SdhException) ex).getErrorCode())
                        .isEqualTo(SdhErrorCode.MAPPING_TARGET_FIELD_UNKNOWN));
    }

    // ── MAPPING_TARGET_FIELD_DUPLICATE ────────────────────────────────────────

    @Test
    void throwsDuplicateTargetField() {
        MappingValidator validator = new MappingValidator(schemaReturning(publishedSchema), TRANSFORMS);

        MappingDefinition def = MappingDefinition.draft(
                null,
                "test",
                "Test",
                "EXCEL",
                new SourceKey("ext_id", "SRC"),
                "CRM",
                "customer",
                "crm.customer",
                "1.0.0",
                "1.0.0",
                WriteStrategy.UPSERT,
                UnknownColumnPolicy.LENIENT,
                List.of(
                        new FieldMapping("src1", "name", false, "TRIM", Map.of()),
                        new FieldMapping("src2", "name", false, "TRIM", Map.of())));

        assertThatThrownBy(() -> validator.validate(def))
                .isInstanceOf(SdhException.class)
                .satisfies(ex -> assertThat(((SdhException) ex).getErrorCode())
                        .isEqualTo(SdhErrorCode.MAPPING_TARGET_FIELD_DUPLICATE));
    }

    // ── TRANSFORM_UNKNOWN ─────────────────────────────────────────────────────

    @Test
    void throwsTransformUnknownForUnregisteredFunction() {
        MappingValidator validator = new MappingValidator(schemaReturning(publishedSchema), TRANSFORMS);

        MappingDefinition def = MappingDefinition.draft(
                null,
                "test",
                "Test",
                "EXCEL",
                new SourceKey("ext_id", "SRC"),
                "CRM",
                "customer",
                "crm.customer",
                "1.0.0",
                "1.0.0",
                WriteStrategy.UPSERT,
                UnknownColumnPolicy.LENIENT,
                List.of(new FieldMapping("src", "name", false, "NOT_A_TRANSFORM", Map.of())));

        assertThatThrownBy(() -> validator.validate(def))
                .isInstanceOf(SdhException.class)
                .satisfies(
                        ex -> assertThat(((SdhException) ex).getErrorCode()).isEqualTo(SdhErrorCode.TRANSFORM_UNKNOWN));
    }

    // ── TRANSFORM_PARAM_INVALID ───────────────────────────────────────────────

    @Test
    void throwsTransformParamInvalidForBadDateFormatParams() {
        MappingValidator validator = new MappingValidator(schemaReturning(publishedSchema), TRANSFORMS);

        // DATE_FORMAT without outputPattern
        MappingDefinition def = MappingDefinition.draft(
                null,
                "test",
                "Test",
                "EXCEL",
                new SourceKey("ext_id", "SRC"),
                "CRM",
                "customer",
                "crm.customer",
                "1.0.0",
                "1.0.0",
                WriteStrategy.UPSERT,
                UnknownColumnPolicy.LENIENT,
                List.of(new FieldMapping(
                        "src", "name", false, "DATE_FORMAT", Map.of("inputPatterns", List.of("yyyy-MM-dd")))));

        assertThatThrownBy(() -> validator.validate(def))
                .isInstanceOf(SdhException.class)
                .satisfies(ex ->
                        assertThat(((SdhException) ex).getErrorCode()).isEqualTo(SdhErrorCode.TRANSFORM_PARAM_INVALID));
    }

    // ── happy path ────────────────────────────────────────────────────────────

    @Test
    void validDefinitionPassesWithNoException() {
        MappingValidator validator = new MappingValidator(schemaReturning(publishedSchema), TRANSFORMS);

        MappingDefinition def = MappingDefinition.draft(
                null,
                "test",
                "Test",
                "EXCEL",
                new SourceKey("ext_id", "SRC"),
                "CRM",
                "customer",
                "crm.customer",
                "1.0.0",
                "1.0.0",
                WriteStrategy.UPSERT,
                UnknownColumnPolicy.LENIENT,
                List.of(new FieldMapping("src_name", "name", true, "TRIM", Map.of())));

        assertThatCode(() -> validator.validate(def)).doesNotThrowAnyException();
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private static SchemaRegistry schemaReturning(SchemaDefinition schema) {
        return new SchemaRegistry() {
            @Override
            public void registerSchema(SchemaDefinition definition) {}

            @Override
            public void updateSchema(SchemaDefinition definition) {}

            @Override
            public void publishSchema(String tenantId, String hubType, String schemaId, String version) {}

            @Override
            public SchemaDefinition getSchema(String tenantId, String hubType, String schemaId, String version) {
                return schema;
            }

            @Override
            public java.util.List<SchemaDefinition> listSchemas(String tenantId, String hubType) {
                return List.of();
            }
        };
    }

    private static MappingDefinition minimalDraft() {
        return MappingDefinition.draft(
                null,
                "test",
                "Test",
                "EXCEL",
                new SourceKey("ext_id", "SRC"),
                "CRM",
                "customer",
                "crm.customer",
                "1.0.0",
                "1.0.0",
                WriteStrategy.UPSERT,
                UnknownColumnPolicy.LENIENT,
                List.of());
    }
}
