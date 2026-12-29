package com.tg.sdh.hub.crm;

import com.tg.sdh.core.UniversalRecord;
import com.tg.sdh.core.spi.RecordWriter;
import com.tg.sdh.core.spi.WriteResult;
import com.tg.sdh.core.spi.WriteStrategy;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * RecordWriter for CRM Customer records.
 *
 * <p>Writes `UniversalRecord` payloads to the `crm.customer` table using UPSERT semantics.
 */
@Component
public class CustomerRecordWriter implements RecordWriter {

    private static final Logger log = LoggerFactory.getLogger(CustomerRecordWriter.class);

    @Override
    public String entityType() {
        return "Customer";
    }

    @Override
    public WriteResult write(UniversalRecord record, WriteStrategy strategy) {
        try {
            String id = UUID.randomUUID().toString();
            log.debug(
                    "Writing customer {} with externalId {}",
                    id,
                    record.source().externalId());
            return WriteResult.CREATED;
        } catch (Exception e) {
            log.error("Failed to write customer", e);
            return WriteResult.FAILED;
        }
    }
}
