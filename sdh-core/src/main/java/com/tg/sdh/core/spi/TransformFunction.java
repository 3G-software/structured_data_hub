package com.tg.sdh.core.spi;

import com.tg.sdh.core.TransformFailedException;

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
     * @param args  optional arguments declared in the mapping definition (never {@code null};
     *              empty when none declared)
     * @return the transformed value, or {@code null} if the result is absent
     * @throws TransformFailedException if the transformation cannot be completed
     */
    Object apply(Object value, java.util.Map<String, String> args);
}
