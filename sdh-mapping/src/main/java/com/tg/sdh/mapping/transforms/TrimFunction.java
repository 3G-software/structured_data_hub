package com.tg.sdh.mapping.transforms;

import com.tg.sdh.core.spi.TransformFunction;
import java.util.Map;

/** Strips leading and trailing whitespace from string values. Null input passes through. */
public final class TrimFunction implements TransformFunction {

    @Override
    public Object apply(Object value, Map<String, Object> params) {
        if (value instanceof String s) {
            return s.strip();
        }
        return value;
    }
}
