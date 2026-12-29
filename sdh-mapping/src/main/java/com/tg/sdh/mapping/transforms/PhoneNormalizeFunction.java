package com.tg.sdh.mapping.transforms;

import com.tg.sdh.core.SdhErrorCode;
import com.tg.sdh.core.SdhException;
import com.tg.sdh.core.spi.TransformFunction;
import java.util.Map;

/**
 * Normalises a phone number to digits only. Strips spaces, dashes, dots, parentheses and an
 * optional {@code +86} / {@code 86} country prefix before the remaining 11 digits. Null passes
 * through.
 *
 * <p>Throws {@link TransformFailedException} when the stripped value is non-empty but does not
 * consist solely of digits.
 */
public final class PhoneNormalizeFunction implements TransformFunction {

    @Override
    public Object apply(Object value, Map<String, Object> params) {
        if (value == null) {
            return null;
        }
        String raw = value.toString().strip();
        if (raw.isEmpty()) {
            return null;
        }
        // Remove formatting characters
        String stripped = raw.replaceAll("[\\s\\-().\\+]", "");
        // Strip country code +86 / 86 when followed by 11 digits
        if (stripped.startsWith("86") && stripped.length() == 13) {
            stripped = stripped.substring(2);
        }
        if (!stripped.matches("\\d+")) {
            throw new SdhException(
                    SdhErrorCode.TRANSFORM_FAILED,
                    "PHONE_NORMALIZE: value contains non-digit characters after stripping");
        }
        return stripped;
    }
}
