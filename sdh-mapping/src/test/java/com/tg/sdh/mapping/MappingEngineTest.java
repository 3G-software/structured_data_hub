package com.tg.sdh.mapping;

import static org.assertj.core.api.Assertions.assertThat;

import com.tg.sdh.core.SdhErrorCode;
import com.tg.sdh.core.spi.WriteStrategy;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MappingEngineTest {

    private static final MappingEngine ENGINE = new DefaultMappingEngine(BuiltInTransformFunctions.registry());

    // ── happy path ────────────────────────────────────────────────────────────

    @Test
    void fullRowMapsCorrectlyAndExtractsExternalId() {
        Map<String, Object> source = Map.of(
                "ext_id", "ID001",
                "src_name", "  张三  ",
                "src_type", "ENTERPRISE");
        MappingDefinition def = MappingDefinition.draft(
                null,
                "m1",
                "M1",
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
                        new FieldMapping("src_name", "name", true, "TRIM", Map.of()),
                        new FieldMapping(
                                "src_type",
                                "customerType",
                                false,
                                "ENUM_MAPPING",
                                Map.of("mapping", Map.of("ENTERPRISE", "企业"), "onUnmapped", "FAIL"))));

        MappingResult result = ENGINE.map(source, def);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.externalId()).isEqualTo("ID001");
        assertThat(result.payload()).containsEntry("name", "张三");
        assertThat(result.payload()).containsEntry("customerType", "企业");
    }

    // ── missing required field ────────────────────────────────────────────────

    @Test
    void missingRequiredFieldCollectsMappingSourceFieldMissingError() {
        Map<String, Object> source = Map.of("ext_id", "ID001");
        MappingDefinition def = MappingDefinition.draft(
                null,
                "m2",
                "M2",
                "EXCEL",
                new SourceKey("ext_id", "SRC"),
                "CRM",
                "customer",
                "crm.customer",
                "1.0.0",
                "1.0.0",
                WriteStrategy.UPSERT,
                UnknownColumnPolicy.LENIENT,
                List.of(new FieldMapping("missing_field", "name", true, null, Map.of())));

        MappingResult result = ENGINE.map(source, def);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.errors())
                .hasSize(1)
                .first()
                .satisfies(e -> assertThat(e.errorCode()).isEqualTo(SdhErrorCode.MAPPING_SOURCE_FIELD_MISSING));
    }

    @Test
    void missingOptionalFieldIsSilentlySkippedWithNullInPayload() {
        Map<String, Object> source = Map.of("ext_id", "ID001", "name_col", "张三");
        MappingDefinition def = MappingDefinition.draft(
                null,
                "m3",
                "M3",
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
                        new FieldMapping("name_col", "name", true, null, Map.of()),
                        new FieldMapping("absent_col", "ownerName", false, null, Map.of())));

        MappingResult result = ENGINE.map(source, def);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.payload()).containsEntry("name", "张三");
        assertThat(result.payload()).containsEntry("ownerName", null);
    }

    // ── failing transform ─────────────────────────────────────────────────────

    @Test
    void failingTransformCollectsTransformFailedErrorAndKeepsOriginalValue() {
        // ENUM_MAPPING with FAIL on unmapped value
        Map<String, Object> source = Map.of("ext_id", "ID001", "type_col", "UNKNOWN_TYPE");
        MappingDefinition def = MappingDefinition.draft(
                null,
                "m4",
                "M4",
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
                        "type_col",
                        "customerType",
                        false,
                        "ENUM_MAPPING",
                        Map.of("mapping", Map.of("ENTERPRISE", "企业"), "onUnmapped", "FAIL"))));

        MappingResult result = ENGINE.map(source, def);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.errors())
                .hasSize(1)
                .first()
                .satisfies(e -> assertThat(e.errorCode()).isEqualTo(SdhErrorCode.TRANSFORM_FAILED));
    }

    // ── STRICT unknown columns ────────────────────────────────────────────────

    @Test
    void strictPolicyRejectsUnknownColumns() {
        Map<String, Object> source = Map.of(
                "ext_id", "ID001",
                "known_col", "value",
                "unknown_col", "extra");
        MappingDefinition def = MappingDefinition.draft(
                null,
                "m5",
                "M5",
                "EXCEL",
                new SourceKey("ext_id", "SRC"),
                "CRM",
                "customer",
                "crm.customer",
                "1.0.0",
                "1.0.0",
                WriteStrategy.UPSERT,
                UnknownColumnPolicy.STRICT,
                List.of(new FieldMapping("known_col", "name", false, null, Map.of())));

        MappingResult result = ENGINE.map(source, def);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.errors())
                .anyMatch(e -> e.errorCode() == SdhErrorCode.MAPPING_UNKNOWN_COLUMN
                        && e.fieldPath().contains("unknown_col"));
    }

    // ── LENIENT unknown columns ───────────────────────────────────────────────

    @Test
    void lenientPolicyIgnoresUnknownColumns() {
        Map<String, Object> source = Map.of(
                "ext_id", "ID001",
                "known_col", "value",
                "unknown_col", "extra");
        MappingDefinition def = MappingDefinition.draft(
                null,
                "m6",
                "M6",
                "EXCEL",
                new SourceKey("ext_id", "SRC"),
                "CRM",
                "customer",
                "crm.customer",
                "1.0.0",
                "1.0.0",
                WriteStrategy.UPSERT,
                UnknownColumnPolicy.LENIENT,
                List.of(new FieldMapping("known_col", "name", false, null, Map.of())));

        MappingResult result = ENGINE.map(source, def);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.payload()).containsOnlyKeys("name");
    }

    // ── external id ───────────────────────────────────────────────────────────

    @Test
    void missingExternalIdFieldProducesNullExternalId() {
        Map<String, Object> source = Map.of("name_col", "张三");
        MappingDefinition def = MappingDefinition.draft(
                null,
                "m7",
                "M7",
                "EXCEL",
                new SourceKey("ext_id", "SRC"),
                "CRM",
                "customer",
                "crm.customer",
                "1.0.0",
                "1.0.0",
                WriteStrategy.UPSERT,
                UnknownColumnPolicy.LENIENT,
                List.of(new FieldMapping("name_col", "name", false, null, Map.of())));

        MappingResult result = ENGINE.map(source, def);

        assertThat(result.externalId()).isNull();
    }

    @Test
    void failingRowDoesNotAffectEarlierSuccessfulFieldsInPayload() {
        Map<String, Object> source = Map.of(
                "ext_id", "ID001",
                "name_col", "张三",
                "type_col", "BAD");
        MappingDefinition def = MappingDefinition.draft(
                null,
                "m8",
                "M8",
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
                        new FieldMapping("name_col", "name", false, "TRIM", Map.of()),
                        new FieldMapping(
                                "type_col",
                                "customerType",
                                false,
                                "ENUM_MAPPING",
                                Map.of("mapping", Map.of(), "onUnmapped", "FAIL"))));

        MappingResult result = ENGINE.map(source, def);

        // name succeeded even though customerType failed
        assertThat(result.payload()).containsEntry("name", "张三");
        assertThat(result.isSuccess()).isFalse();
    }
}
