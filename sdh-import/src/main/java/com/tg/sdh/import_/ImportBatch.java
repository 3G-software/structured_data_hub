package com.tg.sdh.import_;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.Objects;

/**
 * Represents a single import batch with status transitions and counts.
 *
 * <p>Status flow: PENDING -> RUNNING -> (SUCCESS | PARTIAL_SUCCESS | FAILED | CANCELLED).
 * Terminal statuses (SUCCESS, PARTIAL_SUCCESS, FAILED, CANCELLED) are immutable.
 *
 * <p>Counts are derived from raw_record.process_status aggregates (design §6.3, D-10).
 */
public record ImportBatch(
        String id,
        String tenantId,
        String sourceSystem,
        String mappingId,
        String mappingVersion,
        String schemaId,
        String schemaVersion,
        ImportBatchStatus status,
        int totalRecords,
        int successCount,
        int failureCount,
        int skippedCount,
        Instant createdAt,
        Instant finishedAt) {

    @JsonCreator
    public ImportBatch(
            @JsonProperty("id") String id,
            @JsonProperty("tenantId") String tenantId,
            @JsonProperty("sourceSystem") String sourceSystem,
            @JsonProperty("mappingId") String mappingId,
            @JsonProperty("mappingVersion") String mappingVersion,
            @JsonProperty("schemaId") String schemaId,
            @JsonProperty("schemaVersion") String schemaVersion,
            @JsonProperty("status") ImportBatchStatus status,
            @JsonProperty("totalRecords") int totalRecords,
            @JsonProperty("successCount") int successCount,
            @JsonProperty("failureCount") int failureCount,
            @JsonProperty("skippedCount") int skippedCount,
            @JsonProperty("createdAt") Instant createdAt,
            @JsonProperty("finishedAt") Instant finishedAt) {
        this.id = Objects.requireNonNull(id);
        this.tenantId = Objects.requireNonNull(tenantId);
        this.sourceSystem = Objects.requireNonNull(sourceSystem);
        this.mappingId = Objects.requireNonNull(mappingId);
        this.mappingVersion = Objects.requireNonNull(mappingVersion);
        this.schemaId = Objects.requireNonNull(schemaId);
        this.schemaVersion = Objects.requireNonNull(schemaVersion);
        this.status = Objects.requireNonNull(status);
        this.totalRecords = totalRecords;
        this.successCount = successCount;
        this.failureCount = failureCount;
        this.skippedCount = skippedCount;
        this.createdAt = Objects.requireNonNull(createdAt);
        this.finishedAt = finishedAt;
    }

    public static ImportBatch pending(
            String id,
            String tenantId,
            String sourceSystem,
            String mappingId,
            String mappingVersion,
            String schemaId,
            String schemaVersion) {
        return new ImportBatch(
                id,
                tenantId,
                sourceSystem,
                mappingId,
                mappingVersion,
                schemaId,
                schemaVersion,
                ImportBatchStatus.PENDING,
                0,
                0,
                0,
                0,
                Instant.now(),
                null);
    }

    public ImportBatch toRunning() {
        if (status != ImportBatchStatus.PENDING) {
            throw new IllegalStateException("Cannot transition from " + status + " to RUNNING");
        }
        return new ImportBatch(
                id,
                tenantId,
                sourceSystem,
                mappingId,
                mappingVersion,
                schemaId,
                schemaVersion,
                ImportBatchStatus.RUNNING,
                totalRecords,
                successCount,
                failureCount,
                skippedCount,
                createdAt,
                finishedAt);
    }

    public ImportBatch withCounts(int total, int success, int failure, int skipped) {
        return new ImportBatch(
                id,
                tenantId,
                sourceSystem,
                mappingId,
                mappingVersion,
                schemaId,
                schemaVersion,
                status,
                total,
                success,
                failure,
                skipped,
                createdAt,
                finishedAt);
    }

    public ImportBatch toTerminal() {
        if (status == ImportBatchStatus.RUNNING) {
            ImportBatchStatus terminal = computeTerminalStatus();
            return new ImportBatch(
                    id,
                    tenantId,
                    sourceSystem,
                    mappingId,
                    mappingVersion,
                    schemaId,
                    schemaVersion,
                    terminal,
                    totalRecords,
                    successCount,
                    failureCount,
                    skippedCount,
                    createdAt,
                    Instant.now());
        }
        throw new IllegalStateException("Cannot transition from " + status + " to terminal status");
    }

    private ImportBatchStatus computeTerminalStatus() {
        if (totalRecords == 0) {
            return ImportBatchStatus.SUCCESS;
        }
        if (successCount == 0) {
            return ImportBatchStatus.FAILED;
        }
        if (successCount == totalRecords) {
            return ImportBatchStatus.SUCCESS;
        }
        return ImportBatchStatus.PARTIAL_SUCCESS;
    }

    public boolean isTerminal() {
        return status == ImportBatchStatus.SUCCESS
                || status == ImportBatchStatus.PARTIAL_SUCCESS
                || status == ImportBatchStatus.FAILED
                || status == ImportBatchStatus.CANCELLED;
    }
}
