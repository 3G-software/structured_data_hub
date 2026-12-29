package com.tg.sdh.mapping.transforms;

import com.tg.sdh.core.SdhErrorCode;
import com.tg.sdh.core.SdhException;
import com.tg.sdh.core.spi.TransformFunction;
import java.util.Map;

/**
 * Maps source enum values to their target equivalents. The {@code mapping} parameter is a
 * {@code Map<String, String>} of {@code sourceValue -> targetValue}. Null input passes through.
 *
 * <p>When the source value is not in the map the {@code onUnmapped} parameter controls behaviour
 * (D-08):
 * <ul>
 *   <li>{@code FAIL} (default) – throws an error
 *   <li>{@code NULL} – returns null
 *   <li>{@code PASSTHROUGH} – returns the source value unchanged
 * </ul>
 */
public final class EnumMappingFunction implements TransformFunction {

    @Override
    public void validateParams(Map<String, Object> params) {
        getMapping(params); // ensures 'mapping' is present and is a map
        String onUnmapped = getOnUnmapped(params);
        if (!onUnmapped.equals("FAIL") && !onUnmapped.equals("NULL") && !onUnmapped.equals("PASSTHROUGH")) {
            throw new SdhException(
                    SdhErrorCode.TRANSFORM_PARAM_INVALID,
                    "ENUM_MAPPING: 'onUnmapped' must be FAIL, NULL or PASSTHROUGH");
        }
    }

    @Override
    public Object apply(Object value, Map<String, Object> params) {
        if (value == null) {
            return null;
        }
        Map<?, ?> mapping = getMapping(params);
        String key = value.toString();
        if (mapping.containsKey(key)) {
            return mapping.get(key);
        }
        String onUnmapped = getOnUnmapped(params);
        return switch (onUnmapped) {
            case "FAIL" ->
                throw new SdhException(SdhErrorCode.TRANSFORM_FAILED, "ENUM_MAPPING: unmapped value '" + key + "'");
            case "NULL" -> null;
            case "PASSTHROUGH" -> value;
            default ->
                throw new SdhException(
                        SdhErrorCode.TRANSFORM_PARAM_INVALID,
                        "ENUM_MAPPING: unknown onUnmapped strategy: " + onUnmapped);
        };
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> getMapping(Map<String, Object> params) {
        Object raw = params.get("mapping");
        if (!(raw instanceof Map<?, ?> m)) {
            throw new SdhException(
                    SdhErrorCode.TRANSFORM_PARAM_INVALID, "ENUM_MAPPING: 'mapping' parameter must be a map");
        }
        return (Map<String, Object>) m;
    }

    private static String getOnUnmapped(Map<String, Object> params) {
        Object raw = params.get("onUnmapped");
        return raw instanceof String s ? s : "FAIL";
    }
}
