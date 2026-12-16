package com.tg.sdh.core;

import java.time.Instant;

/** Immutable record of where a row came from. */
public record SourceInfo(
        String connectorType,
        String connectorId,
        String sourceSystem,
        String externalId,
        Instant sourceCreatedAt,
        Instant sourceUpdatedAt) {

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String connectorType;
        private String connectorId;
        private String sourceSystem;
        private String externalId;
        private Instant sourceCreatedAt;
        private Instant sourceUpdatedAt;

        private Builder() {}

        public Builder connectorType(String v) {
            connectorType = v;
            return this;
        }

        public Builder connectorId(String v) {
            connectorId = v;
            return this;
        }

        public Builder sourceSystem(String v) {
            sourceSystem = v;
            return this;
        }

        public Builder externalId(String v) {
            externalId = v;
            return this;
        }

        public Builder sourceCreatedAt(Instant v) {
            sourceCreatedAt = v;
            return this;
        }

        public Builder sourceUpdatedAt(Instant v) {
            sourceUpdatedAt = v;
            return this;
        }

        public SourceInfo build() {
            return new SourceInfo(
                    connectorType, connectorId, sourceSystem, externalId, sourceCreatedAt, sourceUpdatedAt);
        }
    }
}
