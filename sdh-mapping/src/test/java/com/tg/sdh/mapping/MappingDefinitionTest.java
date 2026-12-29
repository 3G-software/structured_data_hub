package com.tg.sdh.mapping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tg.sdh.core.spi.WriteStrategy;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class MappingDefinitionTest {

    private static final Path TESTDATA = Path.of("../testdata");
    private static final ObjectMapper MAPPER = new ObjectMapper();

    // ── JSON round-trip ───────────────────────────────────────────────────────

    @Test
    void crmAFixtureDeserializesCorrectly() throws Exception {
        MappingDefinition def = MAPPER.readValue(
                TESTDATA.resolve("mappings/crm-a-customer-v1.json").toFile(), MappingDefinition.class);

        assertThat(def.mappingId()).isEqualTo("crm_a_customer_mapping");
        assertThat(def.sourceType()).isEqualTo("EXCEL");
        assertThat(def.sourceKey().externalIdField()).isEqualTo("customer_id");
        assertThat(def.sourceKey().sourceSystem()).isEqualTo("CRM_A");
        assertThat(def.targetHubType()).isEqualTo("CRM");
        assertThat(def.targetEntityType()).isEqualTo("customer");
        assertThat(def.schemaId()).isEqualTo("crm.customer");
        assertThat(def.schemaVersion()).isEqualTo("1.0.0");
        assertThat(def.version()).isEqualTo("1.0.0");
        assertThat(def.status()).isEqualTo(MappingStatus.DRAFT);
        assertThat(def.writeStrategy()).isEqualTo(WriteStrategy.UPSERT);
        assertThat(def.unknownColumns()).isEqualTo(UnknownColumnPolicy.LENIENT);
        assertThat(def.mappings()).hasSize(5);
    }

    @Test
    void crmBFixtureDeserializesCorrectly() throws Exception {
        MappingDefinition def = MAPPER.readValue(
                TESTDATA.resolve("mappings/crm-b-customer-v1.json").toFile(), MappingDefinition.class);

        assertThat(def.mappingId()).isEqualTo("crm_b_customer_mapping");
        assertThat(def.sourceKey().externalIdField()).isEqualTo("account_no");
        assertThat(def.sourceKey().sourceSystem()).isEqualTo("CRM_B");
        assertThat(def.mappings()).hasSize(5);

        // ENUM_MAPPING for customerLevel must have mapping and onUnmapped params
        FieldMapping gradeMapping = def.mappings().stream()
                .filter(m -> "customerLevel".equals(m.targetField()))
                .findFirst()
                .orElseThrow();
        assertThat(gradeMapping.transform()).isEqualTo("ENUM_MAPPING");
        assertThat(gradeMapping.parameters()).containsKey("mapping");
        assertThat(gradeMapping.parameters().get("onUnmapped")).isEqualTo("FAIL");
    }

    @Test
    void deserializedDefinitionHasSourceKeyDetails() throws Exception {
        MappingDefinition def = MAPPER.readValue(
                TESTDATA.resolve("mappings/crm-a-customer-v1.json").toFile(), MappingDefinition.class);

        // externalIdField from fixture is customer_id (D-02)
        assertThat(def.sourceKey().externalIdField()).isEqualTo("customer_id");
    }

    @Test
    void crmAFixtureRoundTripsThroughJson() throws Exception {
        MappingDefinition original = MAPPER.readValue(
                TESTDATA.resolve("mappings/crm-a-customer-v1.json").toFile(), MappingDefinition.class);
        String json = MAPPER.writeValueAsString(original);
        MappingDefinition reread = MAPPER.readValue(json, MappingDefinition.class);

        assertThat(reread.mappingId()).isEqualTo(original.mappingId());
        assertThat(reread.name()).isEqualTo(original.name());
        assertThat(reread.sourceType()).isEqualTo(original.sourceType());
        assertThat(reread.sourceKey()).isEqualTo(original.sourceKey());
        assertThat(reread.targetHubType()).isEqualTo(original.targetHubType());
        assertThat(reread.targetEntityType()).isEqualTo(original.targetEntityType());
        assertThat(reread.schemaId()).isEqualTo(original.schemaId());
        assertThat(reread.schemaVersion()).isEqualTo(original.schemaVersion());
        assertThat(reread.version()).isEqualTo(original.version());
        assertThat(reread.writeStrategy()).isEqualTo(original.writeStrategy());
        assertThat(reread.unknownColumns()).isEqualTo(original.unknownColumns());
        assertThat(reread.mappings()).isEqualTo(original.mappings());
        assertThat(reread.id()).isEqualTo(original.id());
        assertThat(reread.tenantId()).isEqualTo(original.tenantId());
    }

    @Test
    void crmBFixtureRoundTripsThroughJson() throws Exception {
        MappingDefinition original = MAPPER.readValue(
                TESTDATA.resolve("mappings/crm-b-customer-v1.json").toFile(), MappingDefinition.class);
        String json = MAPPER.writeValueAsString(original);
        MappingDefinition reread = MAPPER.readValue(json, MappingDefinition.class);

        assertThat(reread.mappingId()).isEqualTo("crm_b_customer_mapping");
        assertThat(reread.mappings()).isEqualTo(original.mappings());
    }

    // ── lifecycle rules ───────────────────────────────────────────────────────

    @Test
    void draftCanBePublished() {
        MappingDefinition draft = minimalDraft();
        MappingDefinition published = draft.publish(Instant.now());

        assertThat(published.status()).isEqualTo(MappingStatus.PUBLISHED);
        assertThat(published.publishedAt()).isNotNull();
    }

    @Test
    void publishedCannotBePublishedAgain() {
        MappingDefinition published = minimalDraft().publish(Instant.now());

        assertThatThrownBy(() -> published.publish(Instant.now())).isInstanceOf(MappingLifecycleException.class);
    }

    @Test
    void publishedIsImmutable() {
        MappingDefinition published = minimalDraft().publish(Instant.now());

        assertThatThrownBy(() -> published.withDraftContent(null, null, null, null))
                .isInstanceOf(MappingLifecycleException.class);
    }

    @Test
    void draftCanBeUpdated() {
        MappingDefinition draft = minimalDraft();
        MappingDefinition updated = draft.withDraftContent("new name", List.of(), null, null);

        assertThat(updated.name()).isEqualTo("new name");
        assertThat(updated.status()).isEqualTo(MappingStatus.DRAFT);
    }

    @Test
    void draftRejectsInvalidSemver() {
        assertThatThrownBy(() -> minimalDraftWithVersion("1.0")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void draftRejectsBlankMappingId() {
        assertThatThrownBy(() -> MappingDefinition.draft(
                        null,
                        "  ",
                        "name",
                        "EXCEL",
                        new SourceKey("ext_id", "SRC"),
                        "CRM",
                        "customer",
                        "crm.customer",
                        "1.0.0",
                        "1.0.0",
                        WriteStrategy.UPSERT,
                        UnknownColumnPolicy.LENIENT,
                        List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void versionKeyBuiltFromFields() {
        MappingDefinition def = minimalDraft();
        MappingDefinition.VersionKey key = def.versionKey();

        assertThat(key.mappingId()).isEqualTo("test_mapping");
        assertThat(key.version()).isEqualTo("1.0.0");
        assertThat(key.tenantId()).isNull();
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    static MappingDefinition minimalDraft() {
        return minimalDraftWithVersion("1.0.0");
    }

    static MappingDefinition minimalDraftWithVersion(String version) {
        return MappingDefinition.draft(
                null,
                "test_mapping",
                "Test Mapping",
                "EXCEL",
                new SourceKey("ext_id", "TEST_SRC"),
                "CRM",
                "customer",
                "crm.customer",
                "1.0.0",
                version,
                WriteStrategy.UPSERT,
                UnknownColumnPolicy.LENIENT,
                List.of());
    }
}
