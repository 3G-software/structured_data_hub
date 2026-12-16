package com.tg.sdh.schema;

import java.time.Instant;
import java.util.Objects;
import tools.jackson.databind.JsonNode;

/**
 * A single immutable version of a schema (design §4.2). Instances are values: equality and
 * duplication checks use {@code (tenantId, hubType, schemaId, version)}, and lifecycle state
 * changes produce new instances rather than mutating fields.
 *
 * <p>Lifecycle rules (design §4.4):
 * <ul>
 *   <li>DRAFT schemas may be edited via {@link #withDraftContent}</li>
 *   <li>PUBLISHED and DEPRECATED schemas are immutable; edits throw {@code SchemaImmutableException}</li>
 *   <li>{@link #publish} may be called only on a DRAFT schema</li>
 * </ul>
 */
public final class SchemaDefinition {

    private final String id;
    private final String tenantId;
    private final String hubType;
    private final String schemaId;
    private final String name;
    private final String version;
    private final SchemaStatus status;
    private final JsonNode definition;
    private final Instant createdAt;
    private final Instant publishedAt;

    private SchemaDefinition(
            String id,
            String tenantId,
            String hubType,
            String schemaId,
            String name,
            String version,
            SchemaStatus status,
            JsonNode definition,
            Instant createdAt,
            Instant publishedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.hubType = hubType;
        this.schemaId = schemaId;
        this.name = name;
        this.version = version;
        this.status = status;
        this.definition = definition;
        this.createdAt = createdAt;
        this.publishedAt = publishedAt;
    }

    /**
     * Creates a new DRAFT schema version. The {@code version} string must be exact semver
     * ({@code major.minor.patch}).
     */
    public static SchemaDefinition draft(
            String tenantId, String hubType, String schemaId, String name, String version, JsonNode definition) {
        // tenantId null means global schema (D-09); blank non-null is an error
        if (tenantId != null && tenantId.isBlank()) {
            throw new IllegalArgumentException("tenantId must not be blank; pass null for a global schema");
        }
        requireText(hubType, "hubType");
        requireText(schemaId, "schemaId");
        requireText(version, "version");
        Objects.requireNonNull(definition, "definition");
        if (SemanticVersion.parse(version) == null) {
            throw new IllegalArgumentException("version must be exact semver major.minor.patch, got: " + version);
        }
        return new SchemaDefinition(
                null, tenantId, hubType, schemaId, name, version, SchemaStatus.DRAFT, definition, Instant.now(), null);
    }

    /** Internal row (storage layer) constructor used to rehydrate persisted schemas. */
    public static SchemaDefinition restore(
            String id,
            String tenantId,
            String hubType,
            String schemaId,
            String name,
            String version,
            SchemaStatus status,
            JsonNode definition,
            Instant createdAt,
            Instant publishedAt) {
        Objects.requireNonNull(id, "id");
        // tenantId null means global schema (D-09); blank non-null is an error
        if (tenantId != null && tenantId.isBlank()) {
            throw new IllegalArgumentException("tenantId must not be blank; pass null for a global schema");
        }
        requireText(hubType, "hubType");
        requireText(schemaId, "schemaId");
        requireText(version, "version");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(definition, "definition");
        if (SemanticVersion.parse(version) == null) {
            throw new IllegalArgumentException("version must be exact semver major.minor.patch, got: " + version);
        }
        return new SchemaDefinition(
                id, tenantId, hubType, schemaId, name, version, status, definition, createdAt, publishedAt);
    }

    /** Returns a copy with new DRAFT content; throws on PUBLISHED or DEPRECATED. */
    public SchemaDefinition withDraftContent(JsonNode newDefinition, String newName) {
        assertMutable();
        Objects.requireNonNull(newDefinition, "newDefinition");
        return new SchemaDefinition(
                id,
                tenantId,
                hubType,
                schemaId,
                newName != null ? newName : name,
                version,
                SchemaStatus.DRAFT,
                newDefinition,
                createdAt,
                publishedAt);
    }

    /** Returns a PUBLISHED copy carrying {@code publishedAt}; throws unless DRAFT. */
    public SchemaDefinition publish(Instant publishedAt) {
        Objects.requireNonNull(publishedAt, "publishedAt");
        if (status != SchemaStatus.DRAFT) {
            throw new SchemaLifecycleException(
                    "Only a DRAFT schema can be published: %s/%s is %s".formatted(schemaId, version, status));
        }
        return new SchemaDefinition(
                id,
                tenantId,
                hubType,
                schemaId,
                name,
                version,
                SchemaStatus.PUBLISHED,
                definition,
                createdAt,
                publishedAt);
    }

    private void assertMutable() {
        if (status != SchemaStatus.DRAFT) {
            throw new SchemaLifecycleException("Schema %s/%s is %s and immutable; register a new version instead."
                    .formatted(schemaId, version, status));
        }
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }

    public String id() {
        return id;
    }

    public String tenantId() {
        return tenantId;
    }

    public String hubType() {
        return hubType;
    }

    public String schemaId() {
        return schemaId;
    }

    public String name() {
        return name;
    }

    public String version() {
        return version;
    }

    public SchemaStatus status() {
        return status;
    }

    public JsonNode definition() {
        return definition;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant publishedAt() {
        return publishedAt;
    }

    /** Duplicate-detection key: {@code (tenantId, hubType, schemaId, version)}. */
    public VersionKey versionKey() {
        return new VersionKey(tenantId, hubType, schemaId, version);
    }

    /** Value key for the uniqueness rule against duplicate schema versions. */
    public record VersionKey(String tenantId, String hubType, String schemaId, String version) {}
}
