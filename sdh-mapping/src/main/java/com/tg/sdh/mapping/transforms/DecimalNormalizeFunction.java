package com.tg.sdh.mapping.transforms;

import com.tg.sdh.core.SdhErrorCode;
import com.tg.sdh.core.SdhException;
import com.tg.sdh.core.spi.TransformFunction;
import java.math.BigDecimal;
import java.util.Map;

/**
 * Strips thousands separators and normalises a numeric string to its {@link BigDecimal} canonical
 * string form. Null and empty input pass through as null.
 *
 * <p>Throws when the value cannot be parsed as a decimal number.
 */
public final class DecimalNormalizeFunction implements TransformFunction {

    @Override
    public Object apply(Object value, Map<String, Object> params) {
        if (value == null) {
            return null;
        }
        String raw = value.toString().strip();
        if (raw.isEmpty()) {
            return null;
        }
        // Remove thousands separators (comma and narrow non-breaking space)
        String stripped = raw.replace(",", "").replace(" ", "").replace("_", "");
        try {
            return new BigDecimal(stripped).toPlainString();
        } catch (NumberFormatException e) {
            throw new SdhException(
                    SdhErrorCode.TRANSFORM_FAILED, "DECIMAL_NORMALIZE: cannot parse as decimal: '" + raw + "'");
        }
    }
}
