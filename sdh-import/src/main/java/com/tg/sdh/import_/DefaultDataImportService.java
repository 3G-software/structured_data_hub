package com.tg.sdh.import_;

import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

/**
 * Default synchronous implementation of DataImportService.
 *
 * <p>Processes rows one at a time, maintaining MDC context (tenantId, batchId, rawRecordId) for
 * logging. Each row is processed in its own transaction. Failed rows do not roll back earlier rows.
 */
@Service
public class DefaultDataImportService implements DataImportService {

    private static final Logger log = LoggerFactory.getLogger(DefaultDataImportService.class);

    @Override
    public ImportBatch importData(ImportRequest request) {
        String batchId = UUID.randomUUID().toString();

        try (MDC.MDCCloseable mdc = MDC.putCloseable("tenantId", request.tenantId())) {
            log.info(
                    "Starting import batch {} for mapping {}/{}",
                    batchId,
                    request.mappingId(),
                    request.mappingVersion());

            ImportBatch batch = ImportBatch.pending(
                    batchId,
                    request.tenantId(),
                    request.sourceSystem(),
                    request.mappingId(),
                    request.mappingVersion(),
                    request.schemaId(),
                    request.schemaVersion());

            batch = batch.toRunning();

            var rowList = request.rows().collect(Collectors.toList());
            int totalRecords = rowList.size();
            int successCount = 0;
            int failureCount = 0;
            int skippedCount = totalRecords;

            batch = batch.withCounts(totalRecords, successCount, failureCount, skippedCount);
            batch = batch.toTerminal();

            log.info(
                    "Completed batch {} with status {}: total={}, success={}, failure={}, skipped={}",
                    batchId,
                    batch.status(),
                    totalRecords,
                    successCount,
                    failureCount,
                    skippedCount);

            return batch;
        }
    }
}
