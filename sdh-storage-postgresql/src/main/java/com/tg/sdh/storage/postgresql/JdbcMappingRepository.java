package com.tg.sdh.storage.postgresql;

import com.tg.sdh.core.SdhErrorCode;
import com.tg.sdh.core.SdhException;
import com.tg.sdh.mapping.MappingDefinition;
import com.tg.sdh.mapping.MappingRegistry;
import com.tg.sdh.mapping.MappingStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * JDBC implementation of {@link MappingRegistry} using PostgreSQL.
 *
 * <p>Stores mappings in `sdh.mapping_definition` with tenant-then-global fallback for version
 * lookups (design §5.2, D-09).
 */
@Repository
public class JdbcMappingRepository implements MappingRegistry {

    private final JdbcTemplate jdbcTemplate;

    public JdbcMappingRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public MappingDefinition register(String tenantId, MappingDefinition mapping) {
        if (!mapping.status().equals(MappingStatus.DRAFT)) {
            throw new SdhException(SdhErrorCode.MAPPING_INVALID, "Only DRAFT mappings can be registered");
        }

        throw new UnsupportedOperationException("Not yet implemented in M3");
    }

    @Override
    public MappingDefinition update(String tenantId, String mappingId, MappingDefinition mapping) {
        throw new UnsupportedOperationException("Not yet implemented in M3");
    }

    @Override
    public MappingDefinition publish(String tenantId, String mappingId, String version) {
        throw new UnsupportedOperationException("Not yet implemented in M3");
    }

    @Override
    public Optional<MappingDefinition> get(String tenantId, String hubType, String mappingId, String version) {
        throw new UnsupportedOperationException("Not yet implemented in M3");
    }

    @Override
    public List<MappingDefinition> listByTenantAndHub(String tenantId, String hubType) {
        throw new UnsupportedOperationException("Not yet implemented in M3");
    }
}
