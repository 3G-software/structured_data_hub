package com.tg.sdh.import_;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Request to import rows into a Hub via a specific mapping.
 *
 * <p>Wraps a stream of rows and metadata needed to orchestrate the pipeline: mapping version,
 * schema version, batch tracking, and error handling policy.
 */
public record ImportRequest(
        String tenantId,
        String sourceSystem,
        String mappingId,
        String mappingVersion,
        String schemaId,
        String schemaVersion,
        Stream<?> rows) {

    @JsonCreator
    public ImportRequest(
            @JsonProperty("tenantId") String tenantId,
            @JsonProperty("sourceSystem") String sourceSystem,
            @JsonProperty("mappingId") String mappingId,
            @JsonProperty("mappingVersion") String mappingVersion,
            @JsonProperty("schemaId") String schemaId,
            @JsonProperty("schemaVersion") String schemaVersion,
            @JsonProperty("rows") Stream<?> rows) {
        this.tenantId = Objects.requireNonNull(tenantId);
        this.sourceSystem = Objects.requireNonNull(sourceSystem);
        this.mappingId = Objects.requireNonNull(mappingId);
        this.mappingVersion = Objects.requireNonNull(mappingVersion);
        this.schemaId = Objects.requireNonNull(schemaId);
        this.schemaVersion = Objects.requireNonNull(schemaVersion);
        this.rows = Objects.requireNonNull(rows);
    }

    public static ImportRequest of(
            String tenantId,
            String sourceSystem,
            String mappingId,
            String mappingVersion,
            String schemaId,
            String schemaVersion,
            Stream<?> rows) {
        return new ImportRequest(tenantId, sourceSystem, mappingId, mappingVersion, schemaId, schemaVersion, rows);
    }
}
