package com.tg.sdh.mapping.transforms;

import com.tg.sdh.core.SdhErrorCode;
import com.tg.sdh.core.SdhException;
import com.tg.sdh.core.spi.TransformFunction;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

/**
 * Parses a date string using any of the declared {@code inputPatterns} and formats it with
 * {@code outputPattern}.
 *
 * <p>Required parameters:
 * <ul>
 *   <li>{@code inputPatterns} – list of date-format patterns tried in order (must not be empty)
 *   <li>{@code outputPattern} – the output format pattern
 * </ul>
 *
 * <p>Null input passes through. Empty string is converted to null.
 */
public final class DateFormatFunction implements TransformFunction {

    @Override
    public void validateParams(Map<String, Object> params) {
        getInputPatterns(params);
        getOutputPattern(params);
    }

    @Override
    public Object apply(Object value, Map<String, Object> params) {
        if (value == null) {
            return null;
        }
        String raw = value.toString().strip();
        if (raw.isEmpty()) {
            return null;
        }
        List<String> inputPatterns = getInputPatterns(params);
        String outputPattern = getOutputPattern(params);
        DateTimeFormatter out = DateTimeFormatter.ofPattern(outputPattern);
        for (String pattern : inputPatterns) {
            try {
                LocalDate date = LocalDate.parse(raw, DateTimeFormatter.ofPattern(pattern));
                return date.format(out);
            } catch (DateTimeParseException ignored) {
            }
        }
        throw new SdhException(
                SdhErrorCode.TRANSFORM_FAILED,
                "DATE_FORMAT: cannot parse value with any of the provided inputPatterns");
    }

    @SuppressWarnings("unchecked")
    private static List<String> getInputPatterns(Map<String, Object> params) {
        Object raw = params.get("inputPatterns");
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            throw new SdhException(
                    SdhErrorCode.TRANSFORM_PARAM_INVALID, "DATE_FORMAT: 'inputPatterns' must be a non-empty list");
        }
        return (List<String>) list;
    }

    private static String getOutputPattern(Map<String, Object> params) {
        Object raw = params.get("outputPattern");
        if (!(raw instanceof String s) || s.isBlank()) {
            throw new SdhException(
                    SdhErrorCode.TRANSFORM_PARAM_INVALID, "DATE_FORMAT: 'outputPattern' must be a non-blank string");
        }
        return s;
    }
}
