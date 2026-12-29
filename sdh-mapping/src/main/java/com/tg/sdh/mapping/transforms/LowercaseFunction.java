package com.tg.sdh.mapping.transforms;

import com.tg.sdh.core.spi.TransformFunction;
import java.util.Map;

/** Converts a string value to lower-case. Null passes through; non-strings are returned as-is. */
public final class LowercaseFunction implements TransformFunction {

    @Override
    public Object apply(Object value, Map<String, Object> params) {
        if (value instanceof String s) {
            return s.toLowerCase(java.util.Locale.ROOT);
        }
        return value;
    }
}
