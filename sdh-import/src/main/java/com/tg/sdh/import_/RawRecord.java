package com.tg.sdh.import_;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;

/**
 * A raw record from an import batch before any processing.
 *
 * <p>Stores the original row number from the source file, the raw payload, and processing status
 * (RECEIVED, SUCCEEDED, FAILED, SKIPPED). Used for lineage, error tracking, and retry.
 */
public record RawRecord(
        String id,
        String batchId,
        int rowNumber,
        Map<String, Object> rawPayload,
        RawRecordStatus processStatus,
        Instant createdAt) {

    @JsonCreator
    public RawRecord(
            @JsonProperty("id") String id,
            @JsonProperty("batchId") String batchId,
            @JsonProperty("rowNumber") int rowNumber,
            @JsonProperty("rawPayload") Map<String, Object> rawPayload,
            @JsonProperty("processStatus") RawRecordStatus processStatus,
            @JsonProperty("createdAt") Instant createdAt) {
        this.id = Objects.requireNonNull(id);
        this.batchId = Objects.requireNonNull(batchId);
        this.rowNumber = rowNumber;
        this.rawPayload = rawPayload != null ? Map.copyOf(rawPayload) : Map.of();
        this.processStatus = Objects.requireNonNull(processStatus);
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    public static RawRecord received(String id, String batchId, int rowNumber, Map<String, Object> rawPayload) {
        return new RawRecord(id, batchId, rowNumber, rawPayload, RawRecordStatus.RECEIVED, Instant.now());
    }

    public RawRecord withStatus(RawRecordStatus status) {
        return new RawRecord(id, batchId, rowNumber, rawPayload, status, createdAt);
    }
}
