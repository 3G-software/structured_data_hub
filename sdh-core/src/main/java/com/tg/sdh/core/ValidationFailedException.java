package com.tg.sdh.core;

import java.util.List;

/** Thrown when a record fails JSON Schema validation; carries per-field failures. */
public class ValidationFailedException extends SdhException {

    /** One failing field, with its JSON-pointer-style path (e.g. {@code /payload/phone}). */
    public record FieldError(String fieldPath, String message) {}

    private final List<FieldError> fieldErrors;

    public ValidationFailedException(List<FieldError> fieldErrors) {
        super(SdhErrorCode.VALIDATION_FAILED, "Validation failed: " + summarize(fieldErrors));
        this.fieldErrors = List.copyOf(fieldErrors);
    }

    private static String summarize(List<FieldError> errors) {
        return errors.stream()
                .map(e -> e.fieldPath() + " " + e.message())
                .reduce((a, b) -> a + "; " + b)
                .orElse("no field errors");
    }

    public List<FieldError> fieldErrors() {
        return fieldErrors;
    }
}
