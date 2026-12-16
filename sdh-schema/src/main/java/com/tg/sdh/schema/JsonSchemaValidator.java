package com.tg.sdh.schema;

import com.networknt.schema.SpecificationVersion;
import com.networknt.schema.path.PathType;
import com.tg.sdh.core.ValidationFailedException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import tools.jackson.databind.JsonNode;

/**
 * Validates data {@link JsonNode}s against a registered JSON Schema (design D-17). The JSON Schema
 * dialect is fixed to Draft 2020-12 and instance locations are reported as JSON pointers. Compiled
 * schemas are cached by {@code (schemaId, version)}.
 *
 * <p>Messages are structural/type errors only. Values of fields marked {@code x-sdh-sensitive}
 * must never be added to these messages by callers (design §9).
 */
public class JsonSchemaValidator {

    private record CacheKey(String schemaId, String version) {}

    private final com.networknt.schema.SchemaRegistry networkntRegistry =
            com.networknt.schema.SchemaRegistry.withDefaultDialect(
                    SpecificationVersion.DRAFT_2020_12,
                    b -> b.schemaRegistryConfig(new com.networknt.schema.SchemaRegistryConfig.Builder()
                            .pathType(PathType.JSON_POINTER)
                            .build()));

    private final ConcurrentHashMap<CacheKey, com.networknt.schema.Schema> cache = new ConcurrentHashMap<>();

    /**
     * Validates {@code data} against {@code schemaNode}; returns an empty list when valid.
     *
     * @param schemaId  logical schema identifier (used as cache key)
     * @param version   schema version string (used as cache key)
     * @param schemaNode the Draft 2020-12 schema node
     * @param data      data to validate
     * @return list of field errors with JSON-pointer paths; empty on success
     */
    public List<ValidationFailedException.FieldError> validate(
            String schemaId, String version, JsonNode schemaNode, JsonNode data) {
        com.networknt.schema.Schema schema =
                cache.computeIfAbsent(new CacheKey(schemaId, version), k -> networkntRegistry.getSchema(schemaNode));
        List<com.networknt.schema.Error> errors = schema.validate(data);
        if (errors.isEmpty()) {
            return List.of();
        }
        List<ValidationFailedException.FieldError> result = new ArrayList<>();
        for (com.networknt.schema.Error err : errors) {
            result.add(new ValidationFailedException.FieldError(
                    err.getInstanceLocation().toString(), err.getMessage()));
        }
        return List.copyOf(result);
    }

    /** Evicts a cached compiled schema; useful when a DRAFT schema was edited before publish. */
    public void evictCache(String schemaId, String version) {
        cache.remove(new CacheKey(schemaId, version));
    }
}
