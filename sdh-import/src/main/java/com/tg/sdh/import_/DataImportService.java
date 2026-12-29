package com.tg.sdh.import_;

/**
 * Orchestrates the full import pipeline: connector → mapping → normalization → validation →
 * record writing (design §8.5).
 *
 * <p>Flow (per row, one transaction each):
 *
 * <ol>
 *   <li>Save raw_record (status RECEIVED)
 *   <li>Map source row via MappingEngine
 *   <li>Normalize values via NormalizationEngine
 *   <li>Validate against JSON Schema + domain validators
 *   <li>Build UniversalRecord with SourceInfo, SecurityInfo, LineageInfo
 *   <li>Resolve RecordWriter by (hubType, entityType)
 *   <li>Write via RecordWriter, set process_status (SUCCEEDED, FAILED, SKIPPED)
 *   <li>Finalize batch with counts
 * </ol>
 *
 * <p>Blank rows are SKIPPED. Failed rows do not roll back earlier rows. MDC is set with tenantId,
 * batchId, rawRecordId per row (design §14.2).
 */
public interface DataImportService {

    /**
     * Executes a synchronous import batch.
     *
     * @param request import request with rows, mapping version, schema version
     * @return completed batch with counts and status
     */
    ImportBatch importData(ImportRequest request);
}
