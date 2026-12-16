package com.tg.sdh.schema;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tg.sdh.core.SdhErrorCode;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class SchemaDefinitionTest {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private static JsonNode json(String raw) {
        try {
            return MAPPER.readTree(raw);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static SchemaDefinition draft(String version) {
        return SchemaDefinition.draft(
                "t1", "CRM", "crm-customer", "CRM Customer", version, json("{\"type\":\"object\",\"properties\":{}}"));
    }

    // ---- construction / validation ----

    @Test
    void draftHasDraftStatusAndNoPublishedAt() {
        SchemaDefinition d = draft("1.0.0");
        assertThat(d.status()).isEqualTo(SchemaStatus.DRAFT);
        assertThat(d.publishedAt()).isNull();
        assertThat(d.createdAt()).isNotNull();
        assertThat(d.versionKey()).isEqualTo(new SchemaDefinition.VersionKey("t1", "CRM", "crm-customer", "1.0.0"));
    }

    @Test
    void blankFieldsRejected() {
        assertThatThrownBy(() -> SchemaDefinition.draft("", "CRM", "crm-customer", "n", "1.0.0", json("{}")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SchemaDefinition.draft("t1", "CRM", "crm-customer", "n", "1.0.0", null))
                .isInstanceOf(NullPointerException.class);
    }

    // ---- lifecycle: DRAFT editable ----

    @Test
    void draftCanBeEdited() {
        SchemaDefinition d = draft("1.0.0");
        SchemaDefinition edited =
                d.withDraftContent(json("{\"type\":\"object\",\"properties\":{\"k\":{}}}"), "Renamed");
        assertThat(edited.status()).isEqualTo(SchemaStatus.DRAFT);
        assertThat(edited.name()).isEqualTo("Renamed");
        assertThat(edited.definition()).isEqualTo(json("{\"type\":\"object\",\"properties\":{\"k\":{}}}"));
    }

    // ---- lifecycle: PUBLISHED immutable ----

    @Test
    void publishedSchemaCannotBeEdited() {
        SchemaDefinition published = draft("1.0.0").publish(Instant.parse("2026-01-01T00:00:00Z"));
        assertThatThrownBy(() -> published.withDraftContent(json("{}"), null))
                .isInstanceOf(SchemaLifecycleException.class)
                .extracting(e -> ((com.tg.sdh.core.SdhException) e).getErrorCode())
                .isEqualTo(SdhErrorCode.SCHEMA_IMMUTABLE);
    }

    @Test
    void publishSetsStatusAndTimestamp() {
        Instant at = Instant.parse("2026-02-01T12:00:00Z");
        SchemaDefinition published = draft("1.0.0").publish(at);
        assertThat(published.status()).isEqualTo(SchemaStatus.PUBLISHED);
        assertThat(published.publishedAt()).isEqualTo(at);
        assertThat(published.createdAt()).isNotNull();
    }

    @Test
    void publishTwiceRejected() {
        SchemaDefinition published = draft("1.0.0").publish(Instant.now());
        assertThatThrownBy(() -> published.publish(Instant.now()))
                .isInstanceOf(SchemaLifecycleException.class)
                .extracting(e -> ((com.tg.sdh.core.SdhException) e).getErrorCode())
                .isEqualTo(SdhErrorCode.SCHEMA_IMMUTABLE);
    }

    @Test
    void deprecatedSchemaIsAlsoImmutable() {
        SchemaDefinition restored = SchemaDefinition.restore(
                "id-1",
                "t1",
                "CRM",
                "crm-customer",
                "n",
                "1.0.0",
                SchemaStatus.DEPRECATED,
                json("{}"),
                Instant.now(),
                Instant.now());
        assertThatThrownBy(() -> restored.withDraftContent(json("{}"), null))
                .isInstanceOf(SchemaLifecycleException.class);
        assertThatThrownBy(() -> restored.publish(Instant.now())).isInstanceOf(SchemaLifecycleException.class);
    }

    // ---- duplicate version key ----

    @Test
    void duplicateVersionKeyDetectedViaEquality() {
        SchemaDefinition a = draft("1.0.0");
        SchemaDefinition b = draft("1.0.0");
        SchemaDefinition otherVersion = draft("1.1.0");
        SchemaDefinition otherSchema = SchemaDefinition.draft("t1", "CRM", "crm-contact", "n", "1.0.0", json("{}"));
        SchemaDefinition otherTenant = SchemaDefinition.draft("t2", "CRM", "crm-customer", "n", "1.0.0", json("{}"));
        SchemaDefinition otherHub = SchemaDefinition.draft("t1", "ERP", "crm-customer", "n", "1.0.0", json("{}"));

        assertThat(a.versionKey()).isEqualTo(b.versionKey());
        assertThat(a.versionKey()).isNotEqualTo(otherVersion.versionKey());
        assertThat(a.versionKey()).isNotEqualTo(otherSchema.versionKey());
        assertThat(a.versionKey()).isNotEqualTo(otherTenant.versionKey());
        assertThat(a.versionKey()).isNotEqualTo(otherHub.versionKey());
    }

    // ---- semver parsing ----

    @Test
    void validVersionsParse() {
        for (String v : new String[] {"0.0.0", "0.1.0", "1.0.0", "1.2.3", "10.20.30", "1.0.10"}) {
            assertThat(SemanticVersion.parse(v)).as(v).isNotNull();
        }
    }

    @Test
    void invalidVersionsRejected() {
        for (String v : new String[] {
            "1", "1.0", "1.0.0.0", "1.0.0-SNAPSHOT", "1.0.0+build", "v1.0.0", "01.0.0", "1.00.0", "-1.0.0", "", null
        }) {
            assertThat(SemanticVersion.parse(v)).as(String.valueOf(v)).isNull();
        }
    }

    @Test
    void draftRejectsInvalidVersionString() {
        assertThatThrownBy(() -> draft("1.0"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("semver");
    }

    @Test
    void restoreRejectsInvalidVersionString() {
        assertThatThrownBy(() -> SchemaDefinition.restore(
                        "id-1",
                        "t1",
                        "CRM",
                        "crm-customer",
                        "n",
                        "latest",
                        SchemaStatus.DRAFT,
                        json("{}"),
                        Instant.now(),
                        null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void versionsCompareNumerically() {
        assertThat(SemanticVersion.parse("1.10.0")).isGreaterThan(SemanticVersion.parse("1.9.0"));
        assertThat(SemanticVersion.parse("2.0.0")).isGreaterThan(SemanticVersion.parse("1.99.99"));
        assertThat(SemanticVersion.parse("1.0.0")).isEqualTo(SemanticVersion.parse("1.0.0"));
        assertThat(SemanticVersion.parse("1.2.3").rendered()).isEqualTo("1.2.3");
        assertThatCode(() -> SemanticVersion.parse("1.2.3").compareTo(SemanticVersion.parse("1.2.4")))
                .doesNotThrowAnyException();
    }
}
