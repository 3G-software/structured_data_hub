package com.tg.sdh.core;

/** Immutable record tracking how a row was transformed. */
public record LineageInfo(String batchId, String rawRecordId, String mappingVersion, String transformVersion) {

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String batchId;
        private String rawRecordId;
        private String mappingVersion;
        private String transformVersion;

        private Builder() {}

        public Builder batchId(String v) {
            batchId = v;
            return this;
        }

        public Builder rawRecordId(String v) {
            rawRecordId = v;
            return this;
        }

        public Builder mappingVersion(String v) {
            mappingVersion = v;
            return this;
        }

        public Builder transformVersion(String v) {
            transformVersion = v;
            return this;
        }

        public LineageInfo build() {
            return new LineageInfo(batchId, rawRecordId, mappingVersion, transformVersion);
        }
    }
}
