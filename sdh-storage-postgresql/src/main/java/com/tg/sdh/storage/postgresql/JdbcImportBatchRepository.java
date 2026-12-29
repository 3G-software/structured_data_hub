package com.tg.sdh.storage.postgresql;

import com.tg.sdh.import_.ImportBatch;
import com.tg.sdh.import_.ImportBatchStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * JDBC repository for {@link ImportBatch} persistence to `sdh.import_batch` table.
 *
 * <p>All queries filter by tenant_id. Batch counts are computed from raw_record aggregates
 * (design §6.3, D-10).
 */
@Repository
public class JdbcImportBatchRepository {

    private final JdbcTemplate jdbcTemplate;

    public JdbcImportBatchRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public ImportBatch save(ImportBatch batch) {
        String sql = "INSERT INTO sdh.import_batch "
                + "(id, tenant_id, source_system, mapping_id, mapping_version, schema_id, schema_version, "
                + "status, total_records, success_count, failure_count, skipped_count, created_at, "
                + "finished_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?::sdh.import_batch_status, ?, ?, ?, ?, ?, ?) "
                + "ON CONFLICT (id) DO UPDATE SET "
                + "status = ?, total_records = ?, success_count = ?, failure_count = ?, skipped_count = ?, "
                + "finished_at = ? "
                + "RETURNING id, tenant_id, source_system, mapping_id, mapping_version, schema_id, "
                + "schema_version, status, total_records, success_count, failure_count, skipped_count, "
                + "created_at, finished_at";

        return jdbcTemplate.queryForObject(
                sql,
                (rs, rowNum) -> fromResultSet(rs),
                batch.id(),
                batch.tenantId(),
                batch.sourceSystem(),
                batch.mappingId(),
                batch.mappingVersion(),
                batch.schemaId(),
                batch.schemaVersion(),
                batch.status().name(),
                batch.totalRecords(),
                batch.successCount(),
                batch.failureCount(),
                batch.skippedCount(),
                batch.createdAt(),
                batch.finishedAt(),
                batch.status().name(),
                batch.totalRecords(),
                batch.successCount(),
                batch.failureCount(),
                batch.skippedCount(),
                batch.finishedAt());
    }

    public Optional<ImportBatch> get(String tenantId, String batchId) {
        String sql = "SELECT * FROM sdh.import_batch WHERE tenant_id = ? AND id = ?";

        try {
            return Optional.of(jdbcTemplate.queryForObject(sql, (rs, rowNum) -> fromResultSet(rs), tenantId, batchId));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    private ImportBatch fromResultSet(ResultSet rs) throws SQLException {
        return new ImportBatch(
                rs.getString("id"),
                rs.getString("tenant_id"),
                rs.getString("source_system"),
                rs.getString("mapping_id"),
                rs.getString("mapping_version"),
                rs.getString("schema_id"),
                rs.getString("schema_version"),
                ImportBatchStatus.valueOf(rs.getString("status")),
                rs.getInt("total_records"),
                rs.getInt("success_count"),
                rs.getInt("failure_count"),
                rs.getInt("skipped_count"),
                rs.getObject("created_at", Instant.class),
                rs.getObject("finished_at", Instant.class));
    }
}
