package com.tg.sdh.core;

/**
 * Thrown when a registered transform function raises during execution. The message must never
 * include raw field values for fields marked {@code x-sdh-sensitive} (design §9).
 */
public class TransformFailedException extends SdhException {

    public TransformFailedException(String functionName, Throwable cause) {
        super(
                SdhErrorCode.TRANSFORM_FAILED,
                "Transform function '%s' failed: %s".formatted(functionName, cause.getMessage()),
                cause);
    }
}
