package com.tg.sdh.storage.postgresql;

import com.tg.sdh.import_.RawRecord;
import com.tg.sdh.import_.RawRecordStatus;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * JDBC repository for {@link RawRecord} persistence to `sdh.raw_record` table.
 *
 * <p>All queries filter by tenant_id. Raw records keep the original row number and payload for
 * lineage and retry (design §6.1, D-10).
 */
@Repository
public class JdbcRawRecordRepository {

    private final JdbcTemplate jdbcTemplate;

    public JdbcRawRecordRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public RawRecord save(String tenantId, RawRecord record) {
        throw new UnsupportedOperationException("Not yet implemented in M3");
    }

    public void updateStatus(String tenantId, String recordId, RawRecordStatus status) {
        throw new UnsupportedOperationException("Not yet implemented in M3");
    }

    public Optional<RawRecord> get(String tenantId, String recordId) {
        throw new UnsupportedOperationException("Not yet implemented in M3");
    }
}
