package com.tg.sdh.mapping;

import com.tg.sdh.core.SdhErrorCode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Outcome of mapping one source row (design §8.2 extended per the M2 plan). Never thrown for data
 * errors; all per-field problems are collected here.
 *
 * @param payload    the mapped target payload (present even when errors exist, for preview use)
 * @param externalId the value of the source key's external id field, or null when absent
 * @param errors     per-field problems in encounter order; empty when the row mapped cleanly
 */
public record MappingResult(Map<String, Object> payload, String externalId, List<Error> errors) {

    public MappingResult {
        payload = payload != null ? Collections.unmodifiableMap(new LinkedHashMap<>(payload)) : Map.of();
        errors = errors != null ? List.copyOf(new ArrayList<>(errors)) : List.of();
    }

    /** Convenience for a row that mapped without any error. */
    public static MappingResult success(Map<String, Object> payload, String externalId) {
        return new MappingResult(payload, externalId, List.of());
    }

    /** True when no per-field errors were collected. */
    public boolean isSuccess() {
        return errors.isEmpty();
    }

    /**
     * One collected problem: the JSON-pointer-style field path, the stable error code and a
     * human-readable message.
     */
    public record Error(String fieldPath, SdhErrorCode errorCode, String message) {}
}
