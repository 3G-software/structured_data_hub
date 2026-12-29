package com.tg.sdh.mapping.transforms;

import com.tg.sdh.core.spi.TransformFunction;
import java.util.Map;

/** Converts a string value to upper-case. Null passes through; non-strings are returned as-is. */
public final class UppercaseFunction implements TransformFunction {

    @Override
    public Object apply(Object value, Map<String, Object> params) {
        if (value instanceof String s) {
            return s.toUpperCase(java.util.Locale.ROOT);
        }
        return value;
    }
}
