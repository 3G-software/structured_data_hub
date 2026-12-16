package com.tg.sdh.core;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class UniversalRecordTest {

    private static final Instant NOW = Instant.parse("2026-01-15T10:00:00Z");

    private static UniversalRecord.Builder minimalBuilder() {
        return UniversalRecord.builder()
                .id("rec-001")
                .tenantId("t1")
                .hubType("CRM")
                .entityType("CUSTOMER")
                .schemaId("crm-customer")
                .schemaVersion("1.0.0");
    }

    @Test
    void builderSetsAllFields() {
        SourceInfo source = SourceInfo.builder()
                .connectorType("FILE")
                .connectorId("conn-1")
                .sourceSystem("CRM_A")
                .externalId("ext-42")
                .build();

        SecurityInfo security = SecurityInfo.builder()
                .classification(Classification.CONFIDENTIAL)
                .ownerId("user-1")
                .departmentId("dept-sales")
                .allowedRoles(List.of("ADMIN", "MANAGER"))
                .build();

        LineageInfo lineage = LineageInfo.builder()
                .batchId("batch-7")
                .rawRecordId("raw-99")
                .mappingVersion("v2")
                .transformVersion("v1")
                .build();

        UniversalRecord rec = minimalBuilder()
                .source(source)
                .security(security)
                .lineage(lineage)
                .payload(Map.of("name", "Acme"))
                .attributes(Map.of("score", 42))
                .version(3L)
                .createdAt(NOW)
                .updatedAt(NOW)
                .build();

        assertThat(rec.id()).isEqualTo("rec-001");
        assertThat(rec.tenantId()).isEqualTo("t1");
        assertThat(rec.hubType()).isEqualTo("CRM");
        assertThat(rec.entityType()).isEqualTo("CUSTOMER");
        assertThat(rec.schemaId()).isEqualTo("crm-customer");
        assertThat(rec.schemaVersion()).isEqualTo("1.0.0");
        assertThat(rec.source()).isEqualTo(source);
        assertThat(rec.security()).isEqualTo(security);
        assertThat(rec.lineage()).isEqualTo(lineage);
        assertThat(rec.payload()).containsEntry("name", "Acme");
        assertThat(rec.attributes()).containsEntry("score", 42);
        assertThat(rec.version()).isEqualTo(3L);
        assertThat(rec.createdAt()).isEqualTo(NOW);
        assertThat(rec.updatedAt()).isEqualTo(NOW);
    }

    @Test
    void nullPayloadBecomesEmptyMap() {
        UniversalRecord rec = minimalBuilder().payload(null).build();
        assertThat(rec.payload()).isEmpty();
    }

    @Test
    void nullAttributesBecomesEmptyMap() {
        UniversalRecord rec = minimalBuilder().attributes(null).build();
        assertThat(rec.attributes()).isEmpty();
    }

    @Test
    void payloadIsImmutable() {
        UniversalRecord rec = minimalBuilder().payload(Map.of("k", "v")).build();
        assertThat(rec.payload()).containsEntry("k", "v");
    }

    @Test
    void withPayloadReturnsNewRecord() {
        UniversalRecord original = minimalBuilder().payload(Map.of("a", "1")).build();
        UniversalRecord updated = original.withPayload(Map.of("b", "2"));

        assertThat(updated.payload()).containsEntry("b", "2");
        assertThat(original.payload()).containsEntry("a", "1");
        assertThat(updated.id()).isEqualTo(original.id());
    }

    @Test
    void withAttributesReturnsNewRecord() {
        UniversalRecord original = minimalBuilder().attributes(Map.of("x", "y")).build();
        UniversalRecord updated = original.withAttributes(Map.of("z", "w"));

        assertThat(updated.attributes()).containsEntry("z", "w");
        assertThat(original.attributes()).containsEntry("x", "y");
    }

    @Test
    void withLineageReturnsNewRecord() {
        LineageInfo first = LineageInfo.builder().batchId("b1").build();
        LineageInfo second = LineageInfo.builder().batchId("b2").build();
        UniversalRecord original = minimalBuilder().lineage(first).build();
        UniversalRecord updated = original.withLineage(second);

        assertThat(updated.lineage().batchId()).isEqualTo("b2");
        assertThat(original.lineage().batchId()).isEqualTo("b1");
    }

    @Test
    void withSecurityReturnsNewRecord() {
        SecurityInfo first =
                SecurityInfo.builder().classification(Classification.PUBLIC).build();
        SecurityInfo second =
                SecurityInfo.builder().classification(Classification.RESTRICTED).build();
        UniversalRecord original = minimalBuilder().security(first).build();
        UniversalRecord updated = original.withSecurity(second);

        assertThat(updated.security().classification()).isEqualTo(Classification.RESTRICTED);
        assertThat(original.security().classification()).isEqualTo(Classification.PUBLIC);
    }

    @Test
    void securityInfoNullListsAreEmpty() {
        SecurityInfo sec = SecurityInfo.builder()
                .classification(Classification.INTERNAL)
                .ownerId("u1")
                .build();

        assertThat(sec.allowedUsers()).isEmpty();
        assertThat(sec.allowedDepartments()).isEmpty();
        assertThat(sec.allowedRoles()).isEmpty();
    }

    @Test
    void jsonRoundTrip() throws Exception {
        ObjectMapper mapper = JsonMapper.builder().build();

        UniversalRecord original = minimalBuilder()
                .payload(Map.of("name", "Acme Corp", "customerType", "企业"))
                .security(SecurityInfo.builder()
                        .classification(Classification.INTERNAL)
                        .ownerId("user-1")
                        .build())
                .lineage(LineageInfo.builder()
                        .batchId("batch-1")
                        .rawRecordId("raw-1")
                        .build())
                .version(1L)
                .build();

        String json = mapper.writeValueAsString(original);
        UniversalRecord restored = mapper.readValue(json, UniversalRecord.class);

        assertThat(restored.id()).isEqualTo(original.id());
        assertThat(restored.tenantId()).isEqualTo(original.tenantId());
        assertThat(restored.hubType()).isEqualTo(original.hubType());
        assertThat(restored.payload()).containsEntry("name", "Acme Corp");
        assertThat(restored.payload()).containsEntry("customerType", "企业");
        assertThat(restored.security().classification()).isEqualTo(Classification.INTERNAL);
        assertThat(restored.security().ownerId()).isEqualTo("user-1");
        assertThat(restored.security().allowedUsers()).isEmpty();
        assertThat(restored.lineage().batchId()).isEqualTo("batch-1");
        assertThat(restored.version()).isEqualTo(1L);
    }
}
