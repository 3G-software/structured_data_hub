package com.tg.sdh.core;

/**
 * Root of the SDH exception hierarchy. Always carries a stable {@link SdhErrorCode} so callers
 * can switch on the code rather than the class.
 */
public class SdhException extends RuntimeException {

    private final SdhErrorCode errorCode;

    public SdhException(SdhErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public SdhException(SdhErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    /** Stable machine-readable code; never changes across releases. */
    public SdhErrorCode getErrorCode() {
        return errorCode;
    }
}
