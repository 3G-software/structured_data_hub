package com.tg.sdh.core;

import java.time.Instant;
import java.util.Map;

/**
 * SDH's internal data-exchange model. Every stage of the import pipeline passes data as a
 * UniversalRecord. Hub RecordWriters convert it to domain objects before persistence.
 */
public record UniversalRecord(
        String id,
        String tenantId,
        String hubType,
        String entityType,
        String schemaId,
        String schemaVersion,
        SourceInfo source,
        SecurityInfo security,
        LineageInfo lineage,
        Map<String, Object> payload,
        Map<String, Object> attributes,
        Long version,
        Instant createdAt,
        Instant updatedAt) {

    /** Canonical constructor: null maps become empty. */
    public UniversalRecord {
        payload = payload != null ? Map.copyOf(payload) : Map.of();
        attributes = attributes != null ? Map.copyOf(attributes) : Map.of();
    }

    public static Builder builder() {
        return new Builder();
    }

    public UniversalRecord withPayload(Map<String, Object> newPayload) {
        return new UniversalRecord(
                id,
                tenantId,
                hubType,
                entityType,
                schemaId,
                schemaVersion,
                source,
                security,
                lineage,
                newPayload,
                attributes,
                version,
                createdAt,
                updatedAt);
    }

    public UniversalRecord withAttributes(Map<String, Object> newAttributes) {
        return new UniversalRecord(
                id,
                tenantId,
                hubType,
                entityType,
                schemaId,
                schemaVersion,
                source,
                security,
                lineage,
                payload,
                newAttributes,
                version,
                createdAt,
                updatedAt);
    }

    public UniversalRecord withLineage(LineageInfo newLineage) {
        return new UniversalRecord(
                id,
                tenantId,
                hubType,
                entityType,
                schemaId,
                schemaVersion,
                source,
                security,
                newLineage,
                payload,
                attributes,
                version,
                createdAt,
                updatedAt);
    }

    public UniversalRecord withSecurity(SecurityInfo newSecurity) {
        return new UniversalRecord(
                id,
                tenantId,
                hubType,
                entityType,
                schemaId,
                schemaVersion,
                source,
                newSecurity,
                lineage,
                payload,
                attributes,
                version,
                createdAt,
                updatedAt);
    }

    public static final class Builder {
        private String id;
        private String tenantId;
        private String hubType;
        private String entityType;
        private String schemaId;
        private String schemaVersion;
        private SourceInfo source;
        private SecurityInfo security;
        private LineageInfo lineage;
        private Map<String, Object> payload;
        private Map<String, Object> attributes;
        private Long version;
        private Instant createdAt;
        private Instant updatedAt;

        private Builder() {}

        public Builder id(String v) {
            id = v;
            return this;
        }

        public Builder tenantId(String v) {
            tenantId = v;
            return this;
        }

        public Builder hubType(String v) {
            hubType = v;
            return this;
        }

        public Builder entityType(String v) {
            entityType = v;
            return this;
        }

        public Builder schemaId(String v) {
            schemaId = v;
            return this;
        }

        public Builder schemaVersion(String v) {
            schemaVersion = v;
            return this;
        }

        public Builder source(SourceInfo v) {
            source = v;
            return this;
        }

        public Builder security(SecurityInfo v) {
            security = v;
            return this;
        }

        public Builder lineage(LineageInfo v) {
            lineage = v;
            return this;
        }

        public Builder payload(Map<String, Object> v) {
            payload = v;
            return this;
        }

        public Builder attributes(Map<String, Object> v) {
            attributes = v;
            return this;
        }

        public Builder version(Long v) {
            version = v;
            return this;
        }

        public Builder createdAt(Instant v) {
            createdAt = v;
            return this;
        }

        public Builder updatedAt(Instant v) {
            updatedAt = v;
            return this;
        }

        public UniversalRecord build() {
            return new UniversalRecord(
                    id,
                    tenantId,
                    hubType,
                    entityType,
                    schemaId,
                    schemaVersion,
                    source,
                    security,
                    lineage,
                    payload,
                    attributes,
                    version,
                    createdAt,
                    updatedAt);
        }
    }
}
