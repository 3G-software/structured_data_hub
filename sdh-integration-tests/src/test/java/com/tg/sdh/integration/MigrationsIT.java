package com.tg.sdh.integration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Set;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
class MigrationsIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @BeforeAll
    static void migrate() {
        migrate("classpath:db/migration/sdh", "sdh", "flyway_history_sdh");
        migrate("classpath:db/migration/crm", "crm", "flyway_history_crm");
    }

    private static void migrate(String location, String schema, String historyTable) {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations(location)
                .schemas(schema)
                .table(historyTable)
                .load()
                .migrate();
    }

    @Test
    void sdhMetadataTablesExist() throws Exception {
        Set<String> tables = names("select table_name from information_schema.tables where table_schema = ?", "sdh");
        for (String expected : Set.of(
                "schema_definition",
                "connector",
                "mapping_definition",
                "import_batch",
                "raw_record",
                "validation_error")) {
            assertTrue(tables.contains(expected), "missing sdh." + expected);
        }
    }

    @Test
    void crmCustomerUsesCustomerTypeNotIndustry() throws Exception {
        Set<String> columns = names(
                "select column_name from information_schema.columns where table_schema = ? and table_name = 'customer'",
                "crm");
        assertTrue(columns.contains("customer_type"));
        assertFalse(columns.contains("industry"));
    }

    @Test
    void sdhIndexesExist() throws Exception {
        Set<String> indexes = names("select indexname from pg_indexes where schemaname = ?", "sdh");
        for (String expected : Set.of(
                "uk_schema_tenant_version",
                "uk_schema_global_version",
                "uk_mapping_tenant_version",
                "uk_mapping_global_version",
                "idx_raw_record_tenant_batch",
                "idx_validation_error_tenant_batch")) {
            assertTrue(indexes.contains(expected), "missing index " + expected);
        }
    }

    @Test
    void crmIndexesExist() throws Exception {
        Set<String> indexes = names("select indexname from pg_indexes where schemaname = ?", "crm");
        for (String expected : Set.of(
                "uk_customer_source",
                "idx_customer_tenant_name",
                "idx_customer_tenant_owner",
                "idx_customer_attributes")) {
            assertTrue(indexes.contains(expected), "missing index " + expected);
        }
    }

    @Test
    void globalSchemaVersionIsUniqueButTenantOverrideIsAllowed() throws Exception {
        String insert =
                "insert into sdh.schema_definition (tenant_id, hub_type, schema_id, name, version, status, definition)"
                        + " values (?, 'crm', 'customer', 'Customer', '1.0.0', 'PUBLISHED', '{}'::jsonb)";
        exec(insert, null);
        exec(insert, "tenant-a");
        boolean duplicateRejected = false;
        try {
            exec(insert, null);
        } catch (SQLException expected) {
            duplicateRejected = true;
        }
        assertTrue(duplicateRejected, "duplicate global schema version must be rejected");
    }

    @Test
    void eachHubHasItsOwnFlywayHistoryTable() throws Exception {
        Set<String> sdhTables = names("select table_name from information_schema.tables where table_schema = ?", "sdh");
        Set<String> crmTables = names("select table_name from information_schema.tables where table_schema = ?", "crm");
        assertTrue(sdhTables.contains("flyway_history_sdh"));
        assertTrue(crmTables.contains("flyway_history_crm"));
    }

    private static void exec(String sql, String tenantId) throws SQLException {
        try (Connection c = connect();
                PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, tenantId);
            ps.executeUpdate();
        }
    }

    private static Set<String> names(String sql, String param) throws SQLException {
        try (Connection c = connect();
                PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                Set<String> result = new HashSet<>();
                while (rs.next()) {
                    result.add(rs.getString(1));
                }
                return result;
            }
        }
    }

    private static Connection connect() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }
}
