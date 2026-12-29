package com.tg.sdh.mapping;

import java.util.List;
import java.util.Optional;

/**
 * Registry for storing and retrieving published and draft mappings.
 *
 * <p>All queries filter by tenant_id. Tenant-specific versions take precedence over global
 * versions (tenant_id IS NULL) when multiple versions exist.
 */
public interface MappingRegistry {

    /**
     * Registers a new draft mapping.
     *
     * @param tenantId tenant identifier, or null for global
     * @param mapping the mapping definition in DRAFT status
     * @return the saved mapping with generated ID
     * @throws com.tg.sdh.core.SdhException if the mapping violates constraints (checked during
     *     save)
     */
    MappingDefinition register(String tenantId, MappingDefinition mapping);

    /**
     * Updates a mapping in DRAFT status.
     *
     * @param tenantId tenant identifier
     * @param mappingId mapping identifier
     * @param mapping updated mapping definition (must be DRAFT)
     * @return the updated mapping
     * @throws com.tg.sdh.core.SdhException if the mapping is not DRAFT or not found
     */
    MappingDefinition update(String tenantId, String mappingId, MappingDefinition mapping);

    /**
     * Publishes a mapping, moving it from DRAFT to PUBLISHED and making it immutable.
     *
     * @param tenantId tenant identifier
     * @param mappingId mapping identifier
     * @param version version to publish
     * @return the published mapping
     * @throws com.tg.sdh.core.SdhException if the mapping is not DRAFT or not found
     */
    MappingDefinition publish(String tenantId, String mappingId, String version);

    /**
     * Retrieves a mapping by exact version, with tenant-then-global fallback.
     *
     * @param tenantId tenant identifier
     * @param hubType hub type (e.g., "CRM")
     * @param mappingId mapping identifier
     * @param version semantic version
     * @return the mapping, or empty if not found
     */
    Optional<MappingDefinition> get(String tenantId, String hubType, String mappingId, String version);

    /**
     * Lists all mappings for a tenant and hub, across all versions.
     *
     * @param tenantId tenant identifier, or null to include only global mappings
     * @param hubType hub type
     * @return list of mappings
     */
    List<MappingDefinition> listByTenantAndHub(String tenantId, String hubType);
}
