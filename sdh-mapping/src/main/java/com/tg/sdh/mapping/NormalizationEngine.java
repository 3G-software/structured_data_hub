package com.tg.sdh.mapping;

import java.util.Map;

/**
 * Applies schema-driven type coercion to a mapped payload (design §8.3, D-06). Converts values to
 * the type declared in the target schema: number-like strings to numbers, {@code "true"}/
 * {@code "false"} strings to booleans, and empty strings to null for nullable fields.
 *
 * <p>Coercion failures are collected in {@link NormalizeResult#errors()} rather than thrown.
 */
public interface NormalizationEngine {

    /**
     * Normalises {@code input} using the schema carried by {@code context}.
     *
     * @param input   the mapped payload to coerce
     * @param context carries the target schema
     * @return the coercion outcome, never null
     */
    NormalizeResult normalize(Map<String, Object> input, NormalizationContext context);
}
