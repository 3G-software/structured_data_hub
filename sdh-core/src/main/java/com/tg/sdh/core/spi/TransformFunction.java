package com.tg.sdh.core.spi;

import com.tg.sdh.core.TransformFailedException;
import java.util.Map;

/**
 * SPI for a named, registered value transformation.
 *
 * <p>All transform functions must be explicitly registered and allowlisted before they can be
 * referenced from mapping definitions. Executing arbitrary code from mapping JSON is prohibited
 * (design §9).
 *
 * <p>Implementations must be stateless and produce no side effects.
 */
@FunctionalInterface
public interface TransformFunction {

    /**
     * Transforms a single field value.
     *
     * @param value the raw source value (may be {@code null})
     * @param params optional parameters declared in the mapping definition (never {@code null};
     *               empty when none declared); values may be strings, numbers, booleans or nested
     *               maps, matching the JSON of the mapping definition
     * @return the transformed value, or {@code null} if the result is absent
     * @throws TransformFailedException if the transformation cannot be completed
     */
    Object apply(Object value, Map<String, Object> params);

    /**
     * Validates the parameters declared for this function in a mapping definition. Called when a
     * mapping is registered, before any data is processed. The default accepts everything;
     * functions with required parameters override this and throw
     * {@code SdhException(TRANSFORM_PARAM_INVALID, ...)} on invalid input.
     */
    default void validateParams(Map<String, Object> params) {}
}
