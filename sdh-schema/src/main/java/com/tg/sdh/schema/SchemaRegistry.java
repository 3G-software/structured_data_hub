package com.tg.sdh.schema;

import com.tg.sdh.core.SchemaNotFoundException;
import java.util.List;

/**
 * Service interface for managing schema versions (design §8.1).
 *
 * <p>Lifecycle rules: schemas are registered as DRAFT, optionally updated while DRAFT, then
 * published (immutable from that point). Duplicate version keys are rejected. Every query filters
 * by tenant; {@link #getSchema} applies a tenant-then-global fallback (D-09).
 */
public interface SchemaRegistry {

    /**
     * Persists a new DRAFT schema. The (tenantId, hubType, schemaId, version) tuple must be unique.
     *
     * @throws com.tg.sdh.core.SdhException with {@code SCHEMA_DUPLICATE_VERSION} if the version
     *         key already exists
     * @throws SchemaLifecycleException if {@code definition.status()} is not DRAFT
     */
    void registerSchema(SchemaDefinition definition);

    /**
     * Updates the name and content of an existing DRAFT schema.
     *
     * @throws SchemaLifecycleException if the stored schema is not DRAFT
     * @throws SchemaNotFoundException if no schema with the given version key exists
     */
    void updateSchema(SchemaDefinition definition);

    /**
     * Transitions a DRAFT schema to PUBLISHED (immutable).
     *
     * @throws SchemaLifecycleException if the schema is not currently DRAFT
     * @throws SchemaNotFoundException if no schema with the given version key exists
     */
    void publishSchema(String tenantId, String hubType, String schemaId, String version);

    /**
     * Looks up a schema by exact version with tenant-then-global fallback (D-09).
     *
     * <p>Returns the tenant-specific schema when one exists; falls back to the global schema
     * ({@code tenantId == null}) when no tenant-specific one is found. Returns {@code null} when
     * neither exists.
     */
    SchemaDefinition getSchema(String tenantId, String hubType, String schemaId, String version);

    /**
     * Lists all schemas visible to {@code tenantId} (tenant-specific + global) for the given hub.
     *
     * @return all schemas ordered by schemaId then version; never null
     */
    List<SchemaDefinition> listSchemas(String tenantId, String hubType);
}
