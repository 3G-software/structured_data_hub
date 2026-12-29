package com.tg.sdh.mapping;

import com.tg.sdh.core.SdhErrorCode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Outcome of a normalisation pass. Errors are collected rather than thrown so the pipeline can
 * report them all at once.
 *
 * @param payload the payload after coercion; fields with coercion errors retain their original
 *                value
 * @param errors  per-field coercion failures; empty on a clean pass
 */
public record NormalizeResult(Map<String, Object> payload, List<Error> errors) {

    public NormalizeResult {
        payload = payload != null ? Collections.unmodifiableMap(new LinkedHashMap<>(payload)) : Map.of();
        errors = errors != null ? List.copyOf(new ArrayList<>(errors)) : List.of();
    }

    public boolean isSuccess() {
        return errors.isEmpty();
    }

    /** A coercion failure for one field. */
    public record Error(String fieldPath, SdhErrorCode errorCode, String message) {}
}
