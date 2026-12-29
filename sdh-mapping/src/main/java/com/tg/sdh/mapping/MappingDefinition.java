package com.tg.sdh.mapping;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.tg.sdh.core.spi.WriteStrategy;
import com.tg.sdh.schema.SemanticVersion;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * A single immutable version of a mapping definition (design §5.2). Lifecycle rules match
 * schema versioning (§5.5): DRAFT versions are editable; PUBLISHED versions are immutable.
 *
 * <p>Instances are values: equality and duplication checks use
 * {@code (tenantId, mappingId, version)}.
 */
public final class MappingDefinition {

    private final @JsonProperty("id") String id;
    private final @JsonProperty("tenantId") String tenantId;
    private final @JsonProperty("mappingId") String mappingId;
    private final @JsonProperty("name") String name;
    private final @JsonProperty("sourceType") String sourceType;
    private final @JsonProperty("sourceKey") SourceKey sourceKey;
    private final @JsonProperty("targetHubType") String targetHubType;
    private final @JsonProperty("targetEntityType") String targetEntityType;
    private final @JsonProperty("schemaId") String schemaId;
    private final @JsonProperty("schemaVersion") String schemaVersion;
    private final @JsonProperty("version") String version;
    private final @JsonProperty("status") MappingStatus status;
    private final @JsonProperty("writeStrategy") WriteStrategy writeStrategy;
    private final @JsonProperty("unknownColumns") UnknownColumnPolicy unknownColumns;
    private final @JsonProperty("mappings") List<FieldMapping> mappings;
    // createdAt/publishedAt intentionally excluded from serialisation: not in the JSON DSL
    private final Instant createdAt;
    private final Instant publishedAt;

    private MappingDefinition(
            String id,
            String tenantId,
            String mappingId,
            String name,
            String sourceType,
            SourceKey sourceKey,
            String targetHubType,
            String targetEntityType,
            String schemaId,
            String schemaVersion,
            String version,
            MappingStatus status,
            WriteStrategy writeStrategy,
            UnknownColumnPolicy unknownColumns,
            List<FieldMapping> mappings,
            Instant createdAt,
            Instant publishedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.mappingId = mappingId;
        this.name = name;
        this.sourceType = sourceType;
        this.sourceKey = sourceKey;
        this.targetHubType = targetHubType;
        this.targetEntityType = targetEntityType;
        this.schemaId = schemaId;
        this.schemaVersion = schemaVersion;
        this.version = version;
        this.status = status;
        this.writeStrategy = writeStrategy;
        this.unknownColumns = unknownColumns;
        this.mappings = List.copyOf(mappings);
        this.createdAt = createdAt;
        this.publishedAt = publishedAt;
    }

    /**
     * Creates a new DRAFT mapping (programmatic, e.g. in tests or service code).
     *
     * @param tenantId null for a global mapping (D-09), non-blank for tenant-specific
     */
    public static MappingDefinition draft(
            String tenantId,
            String mappingId,
            String name,
            String sourceType,
            SourceKey sourceKey,
            String targetHubType,
            String targetEntityType,
            String schemaId,
            String schemaVersion,
            String version,
            WriteStrategy writeStrategy,
            UnknownColumnPolicy unknownColumns,
            List<FieldMapping> mappings) {
        validate(
                tenantId,
                mappingId,
                sourceType,
                sourceKey,
                targetHubType,
                targetEntityType,
                schemaId,
                schemaVersion,
                version,
                mappings);
        return new MappingDefinition(
                null,
                tenantId,
                mappingId,
                name != null ? name : mappingId,
                sourceType,
                sourceKey,
                targetHubType,
                targetEntityType,
                schemaId,
                schemaVersion,
                version,
                MappingStatus.DRAFT,
                writeStrategy != null ? writeStrategy : WriteStrategy.UPSERT,
                unknownColumns != null ? unknownColumns : UnknownColumnPolicy.LENIENT,
                mappings,
                Instant.now(),
                null);
    }

    /**
     * Deserialises a mapping from its JSON representation (fixture files or REST input).
     * Fields absent from JSON receive defaults: {@code writeStrategy=UPSERT},
     * {@code unknownColumns=LENIENT}, {@code name=mappingId}, {@code status=DRAFT}.
     */
    @JsonCreator
    public static MappingDefinition fromJson(
            @JsonProperty("mappingId") String mappingId,
            @JsonProperty("name") String name,
            @JsonProperty("sourceType") String sourceType,
            @JsonProperty("sourceKey") SourceKey sourceKey,
            @JsonProperty("targetHubType") String targetHubType,
            @JsonProperty("targetEntityType") String targetEntityType,
            @JsonProperty("schemaId") String schemaId,
            @JsonProperty("schemaVersion") String schemaVersion,
            @JsonProperty("version") String version,
            @JsonProperty("writeStrategy") WriteStrategy writeStrategy,
            @JsonProperty("unknownColumns") UnknownColumnPolicy unknownColumns,
            @JsonProperty("mappings") List<FieldMapping> mappings) {
        return draft(
                null,
                mappingId,
                name,
                sourceType,
                sourceKey,
                targetHubType,
                targetEntityType,
                schemaId,
                schemaVersion,
                version,
                writeStrategy,
                unknownColumns,
                mappings != null ? mappings : List.of());
    }

    /** Rehydrates a persisted mapping (storage layer). */
    public static MappingDefinition restore(
            String id,
            String tenantId,
            String mappingId,
            String name,
            String sourceType,
            SourceKey sourceKey,
            String targetHubType,
            String targetEntityType,
            String schemaId,
            String schemaVersion,
            String version,
            MappingStatus status,
            WriteStrategy writeStrategy,
            UnknownColumnPolicy unknownColumns,
            List<FieldMapping> mappings,
            Instant createdAt,
            Instant publishedAt) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(status, "status");
        validate(
                tenantId,
                mappingId,
                sourceType,
                sourceKey,
                targetHubType,
                targetEntityType,
                schemaId,
                schemaVersion,
                version,
                mappings);
        return new MappingDefinition(
                id,
                tenantId,
                mappingId,
                name != null ? name : mappingId,
                sourceType,
                sourceKey,
                targetHubType,
                targetEntityType,
                schemaId,
                schemaVersion,
                version,
                status,
                writeStrategy != null ? writeStrategy : WriteStrategy.UPSERT,
                unknownColumns != null ? unknownColumns : UnknownColumnPolicy.LENIENT,
                mappings,
                createdAt,
                publishedAt);
    }

    /** Returns a copy with new DRAFT content; throws on PUBLISHED or DEPRECATED. */
    public MappingDefinition withDraftContent(
            String newName,
            List<FieldMapping> newMappings,
            WriteStrategy newWriteStrategy,
            UnknownColumnPolicy newUnknownColumns) {
        assertMutable();
        return new MappingDefinition(
                id,
                tenantId,
                mappingId,
                newName != null ? newName : name,
                sourceType,
                sourceKey,
                targetHubType,
                targetEntityType,
                schemaId,
                schemaVersion,
                version,
                MappingStatus.DRAFT,
                newWriteStrategy != null ? newWriteStrategy : writeStrategy,
                newUnknownColumns != null ? newUnknownColumns : unknownColumns,
                newMappings != null ? newMappings : mappings,
                createdAt,
                publishedAt);
    }

    /** Returns a PUBLISHED copy; throws unless DRAFT. */
    public MappingDefinition publish(Instant at) {
        Objects.requireNonNull(at, "at");
        if (status != MappingStatus.DRAFT) {
            throw new MappingLifecycleException(
                    "Only a DRAFT mapping can be published: %s/%s is %s".formatted(mappingId, version, status));
        }
        return new MappingDefinition(
                id,
                tenantId,
                mappingId,
                name,
                sourceType,
                sourceKey,
                targetHubType,
                targetEntityType,
                schemaId,
                schemaVersion,
                version,
                MappingStatus.PUBLISHED,
                writeStrategy,
                unknownColumns,
                mappings,
                createdAt,
                at);
    }

    private void assertMutable() {
        if (status != MappingStatus.DRAFT) {
            throw new MappingLifecycleException("Mapping %s/%s is %s and immutable; register a new version instead."
                    .formatted(mappingId, version, status));
        }
    }

    private static void validate(
            String tenantId,
            String mappingId,
            String sourceType,
            SourceKey sourceKey,
            String targetHubType,
            String targetEntityType,
            String schemaId,
            String schemaVersion,
            String version,
            List<FieldMapping> mappings) {
        if (tenantId != null && tenantId.isBlank()) {
            throw new IllegalArgumentException("tenantId must not be blank; pass null for global");
        }
        requireText(mappingId, "mappingId");
        requireText(sourceType, "sourceType");
        Objects.requireNonNull(sourceKey, "sourceKey");
        requireText(targetHubType, "targetHubType");
        requireText(targetEntityType, "targetEntityType");
        requireText(schemaId, "schemaId");
        requireText(schemaVersion, "schemaVersion");
        requireText(version, "version");
        if (SemanticVersion.parse(version) == null) {
            throw new IllegalArgumentException("version must be exact semver major.minor.patch, got: " + version);
        }
        Objects.requireNonNull(mappings, "mappings");
    }

    private static void requireText(String v, String field) {
        if (v == null || v.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }

    /** Uniqueness key for duplicate-version detection: {@code (tenantId, mappingId, version)}. */
    public record VersionKey(String tenantId, String mappingId, String version) {}

    public VersionKey versionKey() {
        return new VersionKey(tenantId, mappingId, version);
    }

    // ── accessors ──────────────────────────────────────────────────────────────

    public String id() {
        return id;
    }

    public String tenantId() {
        return tenantId;
    }

    public String mappingId() {
        return mappingId;
    }

    public String name() {
        return name;
    }

    public String sourceType() {
        return sourceType;
    }

    public SourceKey sourceKey() {
        return sourceKey;
    }

    public String targetHubType() {
        return targetHubType;
    }

    public String targetEntityType() {
        return targetEntityType;
    }

    public String schemaId() {
        return schemaId;
    }

    public String schemaVersion() {
        return schemaVersion;
    }

    public String version() {
        return version;
    }

    public MappingStatus status() {
        return status;
    }

    public WriteStrategy writeStrategy() {
        return writeStrategy;
    }

    public UnknownColumnPolicy unknownColumns() {
        return unknownColumns;
    }

    public List<FieldMapping> mappings() {
        return mappings;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant publishedAt() {
        return publishedAt;
    }
}
