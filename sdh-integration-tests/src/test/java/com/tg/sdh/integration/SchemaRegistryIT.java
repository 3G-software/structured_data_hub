package com.tg.sdh.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tg.sdh.core.SdhErrorCode;
import com.tg.sdh.core.SdhException;
import com.tg.sdh.schema.SchemaDefinition;
import com.tg.sdh.schema.SchemaLifecycleException;
import com.tg.sdh.schema.SchemaStatus;
import com.tg.sdh.storage.postgresql.JdbcSchemaRepository;
import java.time.Instant;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Testcontainers
class SchemaRegistryIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    private static DriverManagerDataSource dataSource;
    private JdbcSchemaRepository repo;

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private static JsonNode json(String raw) {
        try {
            return MAPPER.readTree(raw);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @BeforeAll
    static void setup() {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration/sdh")
                .schemas("sdh")
                .table("flyway_history_sdh")
                .load()
                .migrate();

        dataSource = new DriverManagerDataSource();
        dataSource.setUrl(POSTGRES.getJdbcUrl());
        dataSource.setUsername(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        dataSource.setDriverClassName("org.postgresql.Driver");
    }

    @BeforeEach
    void newRepo() {
        repo = new JdbcSchemaRepository(dataSource);
        // Clean up between tests so each test gets a fresh table.
        new org.springframework.jdbc.core.JdbcTemplate(dataSource).update("DELETE FROM sdh.schema_definition");
    }

    // ---- register ----

    @Test
    void registerDraftAndReadBack() {
        SchemaDefinition def = SchemaDefinition.draft(
                "tenant-a", "CRM", "crm-customer", "CRM Customer", "1.0.0", json("{\"type\":\"object\"}"));
        repo.registerSchema(def);

        SchemaDefinition found = repo.getSchema("tenant-a", "CRM", "crm-customer", "1.0.0");
        assertThat(found).isNotNull();
        assertThat(found.id()).isNotNull();
        assertThat(found.status()).isEqualTo(SchemaStatus.DRAFT);
        assertThat(found.hubType()).isEqualTo("CRM");
        assertThat(found.schemaId()).isEqualTo("crm-customer");
        assertThat(found.version()).isEqualTo("1.0.0");
        assertThat(found.tenantId()).isEqualTo("tenant-a");
        assertThat(found.publishedAt()).isNull();
    }

    // ---- publish ----

    @Test
    void publishSetsStatusAndTimestamp() {
        repo.registerSchema(SchemaDefinition.draft("tenant-a", "CRM", "crm-customer", "n", "1.0.0", json("{}")));
        repo.publishSchema("tenant-a", "CRM", "crm-customer", "1.0.0");

        SchemaDefinition found = repo.getSchema("tenant-a", "CRM", "crm-customer", "1.0.0");
        assertThat(found.status()).isEqualTo(SchemaStatus.PUBLISHED);
        assertThat(found.publishedAt()).isNotNull().isBefore(Instant.now().plusSeconds(5));
    }

    // ---- edit after publish fails ----

    @Test
    void editAfterPublishFails() {
        repo.registerSchema(SchemaDefinition.draft("tenant-a", "CRM", "crm-customer", "n", "1.0.0", json("{}")));
        repo.publishSchema("tenant-a", "CRM", "crm-customer", "1.0.0");

        SchemaDefinition published = repo.getSchema("tenant-a", "CRM", "crm-customer", "1.0.0");
        assertThatThrownBy(() -> repo.updateSchema(published)).isInstanceOf(SchemaLifecycleException.class);
    }

    @Test
    void publishTwiceFails() {
        repo.registerSchema(SchemaDefinition.draft("tenant-a", "CRM", "crm-customer", "n", "1.0.0", json("{}")));
        repo.publishSchema("tenant-a", "CRM", "crm-customer", "1.0.0");

        assertThatThrownBy(() -> repo.publishSchema("tenant-a", "CRM", "crm-customer", "1.0.0"))
                .isInstanceOf(SchemaLifecycleException.class);
    }

    // ---- duplicate version fails ----

    @Test
    void duplicateVersionFails() {
        SchemaDefinition def =
                SchemaDefinition.draft("tenant-a", "CRM", "crm-customer", "n", "1.0.0", json("{\"type\":\"object\"}"));
        repo.registerSchema(def);

        assertThatThrownBy(() -> repo.registerSchema(def))
                .isInstanceOf(SdhException.class)
                .extracting(e -> ((SdhException) e).getErrorCode())
                .isEqualTo(SdhErrorCode.SCHEMA_DUPLICATE_VERSION);
    }

    // ---- tenant override beats global ----

    @Test
    void tenantOverrideBeatsGlobal() {
        // Register global schema (tenantId = null)
        repo.registerSchema(SchemaDefinition.draft(
                null,
                "CRM",
                "crm-customer",
                "Global",
                "1.0.0",
                json("{\"type\":\"object\",\"description\":\"global\"}")));

        // Register tenant-specific schema with same (hubType, schemaId, version)
        repo.registerSchema(SchemaDefinition.draft(
                "tenant-a",
                "CRM",
                "crm-customer",
                "Tenant",
                "1.0.0",
                json("{\"type\":\"object\",\"description\":\"tenant-a\"}")));

        SchemaDefinition forTenantA = repo.getSchema("tenant-a", "CRM", "crm-customer", "1.0.0");
        assertThat(forTenantA).isNotNull();
        assertThat(forTenantA.tenantId()).isEqualTo("tenant-a");
        assertThat(forTenantA.definition().path("description").asText()).isEqualTo("tenant-a");
    }

    @Test
    void tenantWithoutOverrideGetsGlobal() {
        repo.registerSchema(
                SchemaDefinition.draft(null, "CRM", "crm-customer", "Global", "1.0.0", json("{\"type\":\"object\"}")));

        SchemaDefinition forTenantB = repo.getSchema("tenant-b", "CRM", "crm-customer", "1.0.0");
        assertThat(forTenantB).isNotNull();
        assertThat(forTenantB.tenantId()).isNull();
    }

    // ---- tenant isolation ----

    @Test
    void tenantXCannotReadTenantYSchema() {
        repo.registerSchema(SchemaDefinition.draft("tenant-x", "CRM", "crm-customer", "X schema", "1.0.0", json("{}")));

        // tenant-y gets null — no tenant-y row and no global fallback row
        SchemaDefinition forY = repo.getSchema("tenant-y", "CRM", "crm-customer", "1.0.0");
        assertThat(forY).isNull();
    }

    // ---- list ----

    @Test
    void listReturnsTenantAndGlobalSchemas() {
        repo.registerSchema(SchemaDefinition.draft(null, "CRM", "crm-customer", "Global", "1.0.0", json("{}")));
        repo.registerSchema(
                SchemaDefinition.draft("tenant-a", "CRM", "crm-contact", "Tenant contact", "1.0.0", json("{}")));
        repo.registerSchema(
                SchemaDefinition.draft("tenant-b", "CRM", "crm-customer", "Other tenant", "1.0.0", json("{}")));

        java.util.List<SchemaDefinition> list = repo.listSchemas("tenant-a", "CRM");
        // Should see global crm-customer and tenant-a crm-contact; NOT tenant-b crm-customer
        assertThat(list).hasSize(2);
        assertThat(list.stream().map(SchemaDefinition::schemaId))
                .containsExactlyInAnyOrder("crm-customer", "crm-contact");
        assertThat(list.stream().map(SchemaDefinition::tenantId)).doesNotContain("tenant-b");
    }

    // ---- update DRAFT ----

    @Test
    void updateDraftChangesContent() {
        repo.registerSchema(SchemaDefinition.draft(
                "tenant-a", "CRM", "crm-customer", "Old name", "1.0.0", json("{\"type\":\"object\"}")));
        SchemaDefinition existing = repo.getSchema("tenant-a", "CRM", "crm-customer", "1.0.0");

        SchemaDefinition updated =
                existing.withDraftContent(json("{\"type\":\"object\",\"description\":\"updated\"}"), "New name");
        repo.updateSchema(updated);

        SchemaDefinition found = repo.getSchema("tenant-a", "CRM", "crm-customer", "1.0.0");
        assertThat(found.name()).isEqualTo("New name");
        assertThat(found.definition().path("description").asText()).isEqualTo("updated");
    }
}
