package com.tg.sdh.storage.postgresql;

import com.tg.sdh.core.SchemaNotFoundException;
import com.tg.sdh.core.SdhErrorCode;
import com.tg.sdh.core.SdhException;
import com.tg.sdh.schema.SchemaDefinition;
import com.tg.sdh.schema.SchemaLifecycleException;
import com.tg.sdh.schema.SchemaRegistry;
import com.tg.sdh.schema.SchemaStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import javax.sql.DataSource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * JDBC-backed implementation of {@link SchemaRegistry} for the {@code sdh.schema_definition} table
 * (design §8.1, D-09, D-15).
 *
 * <p>All queries filter by tenant; {@link #getSchema} applies a tenant-then-global fallback.
 */
public class JdbcSchemaRepository implements SchemaRegistry {

    private final JdbcClient jdbc;
    private final JsonMapper mapper;

    public JdbcSchemaRepository(DataSource dataSource) {
        this.jdbc = JdbcClient.create(dataSource);
        this.mapper = JsonMapper.builder().build();
    }

    public JdbcSchemaRepository(DataSource dataSource, JsonMapper mapper) {
        this.jdbc = JdbcClient.create(dataSource);
        this.mapper = mapper;
    }

    @Override
    public void registerSchema(SchemaDefinition definition) {
        if (definition.status() != SchemaStatus.DRAFT) {
            throw new SchemaLifecycleException("Only DRAFT schemas can be registered; got: " + definition.status());
        }
        try {
            jdbc.sql("""
                            INSERT INTO sdh.schema_definition
                                (tenant_id, hub_type, schema_id, name, version, status, definition)
                            VALUES
                                (:tenantId, :hubType, :schemaId, :name, :version, :status,
                                 CAST(:definition AS JSONB))
                            """)
                    .param("tenantId", definition.tenantId())
                    .param("hubType", definition.hubType())
                    .param("schemaId", definition.schemaId())
                    .param("name", definition.name() != null ? definition.name() : "")
                    .param("version", definition.version())
                    .param("status", SchemaStatus.DRAFT.name())
                    .param("definition", toJson(definition.definition()))
                    .update();
        } catch (DuplicateKeyException e) {
            throw new SdhException(
                    SdhErrorCode.SCHEMA_DUPLICATE_VERSION,
                    "Schema version already exists: %s/%s/%s/%s"
                            .formatted(
                                    definition.tenantId(),
                                    definition.hubType(),
                                    definition.schemaId(),
                                    definition.version()),
                    e);
        }
    }

    @Override
    public void updateSchema(SchemaDefinition definition) {
        int rows = jdbc.sql("""
                        UPDATE sdh.schema_definition
                        SET name = :name,
                            definition = CAST(:definition AS JSONB)
                        WHERE tenant_id IS NOT DISTINCT FROM :tenantId
                          AND hub_type = :hubType
                          AND schema_id = :schemaId
                          AND version = :version
                          AND status = 'DRAFT'
                        """)
                .param("tenantId", definition.tenantId())
                .param("hubType", definition.hubType())
                .param("schemaId", definition.schemaId())
                .param("version", definition.version())
                .param("name", definition.name() != null ? definition.name() : "")
                .param("definition", toJson(definition.definition()))
                .update();
        if (rows == 0) {
            requireExistsOrThrow(
                    definition.tenantId(), definition.hubType(), definition.schemaId(), definition.version());
        }
    }

    @Override
    public void publishSchema(String tenantId, String hubType, String schemaId, String version) {
        int rows = jdbc.sql("""
                        UPDATE sdh.schema_definition
                        SET status = 'PUBLISHED',
                            published_at = NOW()
                        WHERE tenant_id IS NOT DISTINCT FROM :tenantId
                          AND hub_type = :hubType
                          AND schema_id = :schemaId
                          AND version = :version
                          AND status = 'DRAFT'
                        """)
                .param("tenantId", tenantId)
                .param("hubType", hubType)
                .param("schemaId", schemaId)
                .param("version", version)
                .update();
        if (rows == 0) {
            requireExistsOrThrow(tenantId, hubType, schemaId, version);
        }
    }

    @Override
    public SchemaDefinition getSchema(String tenantId, String hubType, String schemaId, String version) {
        // 1. tenant-specific row
        Optional<SchemaDefinition> tenantRow = jdbc.sql("""
                        SELECT * FROM sdh.schema_definition
                        WHERE tenant_id = :tenantId
                          AND hub_type = :hubType
                          AND schema_id = :schemaId
                          AND version = :version
                        LIMIT 1
                        """)
                .param("tenantId", tenantId)
                .param("hubType", hubType)
                .param("schemaId", schemaId)
                .param("version", version)
                .query(this::mapRow)
                .optional();
        if (tenantRow.isPresent()) {
            return tenantRow.get();
        }
        // 2. global fallback (D-09)
        return jdbc.sql("""
                        SELECT * FROM sdh.schema_definition
                        WHERE tenant_id IS NULL
                          AND hub_type = :hubType
                          AND schema_id = :schemaId
                          AND version = :version
                        LIMIT 1
                        """)
                .param("hubType", hubType)
                .param("schemaId", schemaId)
                .param("version", version)
                .query(this::mapRow)
                .optional()
                .orElse(null);
    }

    @Override
    public List<SchemaDefinition> listSchemas(String tenantId, String hubType) {
        return jdbc.sql("""
                        SELECT * FROM sdh.schema_definition
                        WHERE (tenant_id = :tenantId OR tenant_id IS NULL)
                          AND hub_type = :hubType
                        ORDER BY schema_id, version
                        """)
                .param("tenantId", tenantId)
                .param("hubType", hubType)
                .query(this::mapRow)
                .list();
    }

    private void requireExistsOrThrow(String tenantId, String hubType, String schemaId, String version) {
        boolean exists = jdbc.sql("""
                                SELECT COUNT(*) FROM sdh.schema_definition
                                WHERE tenant_id IS NOT DISTINCT FROM :tenantId
                                  AND hub_type = :hubType
                                  AND schema_id = :schemaId
                                  AND version = :version
                                """)
                        .param("tenantId", tenantId)
                        .param("hubType", hubType)
                        .param("schemaId", schemaId)
                        .param("version", version)
                        .query(Integer.class)
                        .single()
                > 0;
        if (!exists) {
            throw new SchemaNotFoundException(tenantId, hubType, schemaId, version);
        }
        // Row exists but is not DRAFT — it's immutable.
        throw new SchemaLifecycleException(
                "Schema %s/%s is not in DRAFT status; create a new version instead.".formatted(schemaId, version));
    }

    private SchemaDefinition mapRow(ResultSet rs, int rowNum) throws SQLException {
        JsonNode definitionNode = fromJson(rs.getString("definition"));
        return SchemaDefinition.restore(
                rs.getString("id"),
                rs.getString("tenant_id"),
                rs.getString("hub_type"),
                rs.getString("schema_id"),
                rs.getString("name"),
                rs.getString("version"),
                SchemaStatus.valueOf(rs.getString("status")),
                definitionNode,
                rs.getTimestamp("created_at").toInstant(),
                rs.getTimestamp("published_at") != null
                        ? rs.getTimestamp("published_at").toInstant()
                        : null);
    }

    private String toJson(JsonNode node) {
        try {
            return mapper.writeValueAsString(node);
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize schema definition", e);
        }
    }

    private JsonNode fromJson(String json) {
        try {
            return mapper.readTree(json);
        } catch (Exception e) {
            throw new RuntimeException("Failed to deserialize schema definition", e);
        }
    }
}
