package com.tg.sdh.mapping;

import com.tg.sdh.core.SdhErrorCode;
import com.tg.sdh.schema.SchemaDefinition;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import tools.jackson.databind.JsonNode;

/**
 * Default {@link NormalizationEngine} implementation (D-06). Stateless and thread-safe.
 *
 * <p>Coercion rules per field, driven by the schema property's {@code type}:
 * <ul>
 *   <li>Empty string on a nullable type (e.g. {@code ["string", "null"]}) becomes null.</li>
 *   <li>String values on a {@code number} or {@code integer} property are parsed to
 *       {@link Number} instances; unparsable values produce a
 *       {@code NORMALIZATION_FAILED} error and keep the original value.</li>
 *   <li>String values {@code "true"}/{@code "false"} on a {@code boolean} property become
 *       booleans; other strings produce an error and keep the original value.</li>
 *   <li>String values on a {@code string} property are left untouched (including trimming is
 *       NOT done here; transforms own whitespace handling).</li>
 * </ul>
 *
 * <p>Fields with no schema property declaration are passed through unchanged.
 */
public final class DefaultNormalizationEngine implements NormalizationEngine {

    private static final Set<String> NUMERIC_TYPES = Set.of("number", "integer");

    @Override
    public NormalizeResult normalize(Map<String, Object> input, NormalizationContext context) {
        SchemaDefinition schema = context.schema();
        JsonNode properties = schema.definition().path("properties");
        Map<String, Object> payload = new LinkedHashMap<>(input);
        List<NormalizeResult.Error> errors = new ArrayList<>();

        for (Map.Entry<String, Object> entry : payload.entrySet()) {
            String field = entry.getKey();
            Object value = entry.getValue();
            JsonNode prop = properties.path(field);
            if (prop.isMissingNode()) {
                continue; // undeclared field: pass through untouched
            }
            JsonNode typeNode = prop.path("type");
            List<String> types = resolveTypes(typeNode);
            if (types.isEmpty()) {
                continue;
            }
            Object coerced = coerce(field, value, types, errors);
            if (coerced != value) {
                payload.put(field, coerced);
            }
        }
        return new NormalizeResult(payload, errors);
    }

    private static List<String> resolveTypes(JsonNode typeNode) {
        List<String> types = new ArrayList<>();
        if (typeNode.isTextual()) {
            types.add(typeNode.textValue());
        } else if (typeNode.isArray()) {
            typeNode.forEach(t -> {
                if (t.isTextual()) {
                    types.add(t.textValue());
                }
            });
        }
        return types;
    }

    private static Object coerce(String field, Object value, List<String> types, List<NormalizeResult.Error> errors) {
        boolean nullable = types.contains("null");
        if (value == null) {
            return value;
        }
        if (value instanceof String s) {
            if (s.isEmpty()) {
                return nullable ? null : s;
            }
            for (String type : types) {
                switch (type) {
                    case "number" -> {
                        return parseNumber(field, s, errors);
                    }
                    case "integer" -> {
                        return parseInteger(field, s, errors);
                    }
                    case "boolean" -> {
                        if (s.equalsIgnoreCase("true")) {
                            return Boolean.TRUE;
                        }
                        if (s.equalsIgnoreCase("false")) {
                            return Boolean.FALSE;
                        }
                        errors.add(new NormalizeResult.Error(
                                "/" + field,
                                SdhErrorCode.NORMALIZATION_FAILED,
                                "Cannot coerce '%s' to boolean".formatted(mask(s))));
                        return value;
                    }
                    default -> {
                        // string and null handled above; anything else untouched
                    }
                }
            }
            return value;
        }
        // non-string values: pass through unchanged
        return value;
    }

    private static Object parseNumber(String field, String s, List<NormalizeResult.Error> errors) {
        try {
            return java.math.BigDecimal.valueOf(Double.parseDouble(s));
        } catch (NumberFormatException e) {
            errors.add(new NormalizeResult.Error(
                    "/" + field, SdhErrorCode.NORMALIZATION_FAILED, "Cannot coerce '%s' to number".formatted(mask(s))));
            return s;
        }
    }

    private static Object parseInteger(String field, String s, List<NormalizeResult.Error> errors) {
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            errors.add(new NormalizeResult.Error(
                    "/" + field,
                    SdhErrorCode.NORMALIZATION_FAILED,
                    "Cannot coerce '%s' to integer".formatted(mask(s))));
            return s;
        }
    }

    /** Values may be sensitive; never include them verbatim in error messages. */
    private static String mask(String value) {
        if (value.length() <= 2) {
            return "***";
        }
        return value.charAt(0) + "***" + value.charAt(value.length() - 1);
    }
}
