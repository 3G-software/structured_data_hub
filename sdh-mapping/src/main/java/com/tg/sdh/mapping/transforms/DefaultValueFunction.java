package com.tg.sdh.mapping.transforms;

import com.tg.sdh.core.SdhErrorCode;
import com.tg.sdh.core.SdhException;
import com.tg.sdh.core.spi.TransformFunction;
import java.util.Map;

/**
 * Returns {@code params["value"]} when the input is null, otherwise passes the input through.
 *
 * <p>Required parameter:
 * <ul>
 *   <li>{@code value} – the default to substitute (may itself be null)
 * </ul>
 */
public final class DefaultValueFunction implements TransformFunction {

    @Override
    public void validateParams(Map<String, Object> params) {
        if (!params.containsKey("value")) {
            throw new SdhException(
                    SdhErrorCode.TRANSFORM_PARAM_INVALID, "DEFAULT_VALUE: required parameter 'value' is missing");
        }
    }

    @Override
    public Object apply(Object value, Map<String, Object> params) {
        if (value != null) {
            return value;
        }
        validateParams(params);
        return params.get("value");
    }
}
