package com.tg.sdh.schema;

import com.tg.sdh.core.SdhErrorCode;
import com.tg.sdh.core.SdhException;
import java.util.Set;
import tools.jackson.databind.JsonNode;

/**
 * Rejects JSON Schema keywords not on the SDH allowlist (design §4). Call at registration time
 * before persisting the schema. Any keyword that is neither in {@link #ALLOWED_KEYWORDS} nor
 * prefixed with {@code x-sdh-} causes a {@link SdhException} with
 * {@link SdhErrorCode#SCHEMA_UNSUPPORTED_KEYWORD}.
 */
public class SchemaKeywordChecker {

    public static final Set<String> ALLOWED_KEYWORDS = Set.of(
            "$schema",
            "$id",
            "title",
            "description",
            "type",
            "properties",
            "required",
            "additionalProperties",
            "enum",
            "const",
            "minLength",
            "maxLength",
            "pattern",
            "format",
            "minimum",
            "maximum",
            "items",
            "minItems",
            "maxItems");

    /**
     * Recursively validates that every keyword in {@code schemaNode} is on the allowlist or is an
     * {@code x-sdh-*} extension.
     *
     * @param schemaNode top-level or nested schema JSON object
     * @throws SdhException with {@link SdhErrorCode#SCHEMA_UNSUPPORTED_KEYWORD} on first
     *         unsupported keyword found
     */
    public void check(JsonNode schemaNode) {
        checkNode(schemaNode);
    }

    private void checkNode(JsonNode node) {
        if (!node.isObject()) {
            return;
        }
        node.properties().forEach(entry -> {
            String keyword = entry.getKey();
            if (!ALLOWED_KEYWORDS.contains(keyword) && !keyword.startsWith("x-sdh-")) {
                throw new SdhException(
                        SdhErrorCode.SCHEMA_UNSUPPORTED_KEYWORD,
                        "Unsupported JSON Schema keyword: '%s'".formatted(keyword));
            }
        });
        // Recurse into sub-schemas held under allowed structural keywords.
        recurseInto(node.path("properties"));
        recurseInto(node.path("items"));
        JsonNode additional = node.path("additionalProperties");
        if (additional.isObject()) {
            checkNode(additional);
        }
    }

    private void recurseInto(JsonNode container) {
        if (container.isMissingNode()) {
            return;
        }
        if (container.isObject()) {
            container.properties().forEach(e -> checkNode(e.getValue()));
        } else if (container.isArray()) {
            container.forEach(this::checkNode);
        }
    }
}
