package com.tg.sdh.mapping;

import java.util.Map;

/**
 * Applies a {@link MappingDefinition} to one source row and returns the mapped payload (design
 * §8.2). Data-level problems (missing required field, transform error, unknown column under STRICT
 * policy) are collected in {@link MappingResult#errors()} rather than thrown, so the pipeline can
 * record them without aborting.
 */
public interface MappingEngine {

    /**
     * Maps {@code source} according to {@code definition}.
     *
     * @param source     the raw source row (column name → value), as produced by a Connector
     * @param definition the mapping to apply
     * @return the mapping outcome, never null; call {@link MappingResult#isSuccess()} to check
     */
    MappingResult map(Map<String, Object> source, MappingDefinition definition);
}
