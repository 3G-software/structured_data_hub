package com.tg.sdh.schema;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import tools.jackson.databind.JsonNode;

/**
 * Typed parse result of {@code x-sdh-*} property-level extensions for a schema (design §4.3).
 * Fields are keyed by the JSON property name (e.g. {@code "phone"}).
 *
 * @param sensitiveFields    fields marked {@code x-sdh-sensitive: true} — must not appear in logs
 * @param searchableFields   fields marked {@code x-sdh-searchable: true}
 * @param indexedFields      fields marked {@code x-sdh-indexed: true}
 * @param uniqueFields       fields marked {@code x-sdh-unique: true}
 * @param displayNames       {@code x-sdh-display-name} per field, if present
 * @param classifications    {@code x-sdh-classification} per field, if present
 */
public record SchemaMetadata(
        Set<String> sensitiveFields,
        Set<String> searchableFields,
        Set<String> indexedFields,
        Set<String> uniqueFields,
        Map<String, String> displayNames,
        Map<String, String> classifications) {

    public SchemaMetadata {
        sensitiveFields = Set.copyOf(sensitiveFields);
        searchableFields = Set.copyOf(searchableFields);
        indexedFields = Set.copyOf(indexedFields);
        uniqueFields = Set.copyOf(uniqueFields);
        displayNames = Map.copyOf(displayNames);
        classifications = Map.copyOf(classifications);
    }

    /** Returns true when the named field is marked sensitive ({@code x-sdh-sensitive: true}). */
    public boolean isSensitive(String fieldName) {
        return sensitiveFields.contains(fieldName);
    }

    /**
     * Parses {@code x-sdh-*} extensions from the {@code properties} object of a JSON Schema node.
     * Returns an empty metadata instance when the schema has no {@code properties} key.
     */
    public static SchemaMetadata parse(JsonNode schemaNode) {
        Set<String> sensitive = new HashSet<>();
        Set<String> searchable = new HashSet<>();
        Set<String> indexed = new HashSet<>();
        Set<String> unique = new HashSet<>();
        Map<String, String> displayNames = new HashMap<>();
        Map<String, String> classifications = new HashMap<>();

        JsonNode properties = schemaNode.path("properties");
        if (!properties.isMissingNode() && properties.isObject()) {
            properties.properties().forEach(entry -> {
                String fieldName = entry.getKey();
                JsonNode prop = entry.getValue();
                if (prop.path("x-sdh-sensitive").asBoolean(false)) {
                    sensitive.add(fieldName);
                }
                if (prop.path("x-sdh-searchable").asBoolean(false)) {
                    searchable.add(fieldName);
                }
                if (prop.path("x-sdh-indexed").asBoolean(false)) {
                    indexed.add(fieldName);
                }
                if (prop.path("x-sdh-unique").asBoolean(false)) {
                    unique.add(fieldName);
                }
                JsonNode displayName = prop.path("x-sdh-display-name");
                if (displayName.isTextual()) {
                    displayNames.put(fieldName, displayName.textValue());
                }
                JsonNode classification = prop.path("x-sdh-classification");
                if (classification.isTextual()) {
                    classifications.put(fieldName, classification.textValue());
                }
            });
        }
        return new SchemaMetadata(sensitive, searchable, indexed, unique, displayNames, classifications);
    }
}
