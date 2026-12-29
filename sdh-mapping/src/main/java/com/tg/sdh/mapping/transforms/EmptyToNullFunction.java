package com.tg.sdh.mapping.transforms;

import com.tg.sdh.core.spi.TransformFunction;
import java.util.Map;

/** Converts an empty or whitespace-only string to {@code null}. Null passes through. */
public final class EmptyToNullFunction implements TransformFunction {

    @Override
    public Object apply(Object value, Map<String, Object> params) {
        if (value instanceof String s && s.isBlank()) {
            return null;
        }
        return value;
    }
}
