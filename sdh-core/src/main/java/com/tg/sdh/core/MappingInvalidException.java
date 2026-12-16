package com.tg.sdh.core;

/** Thrown when a mapping definition fails structural validation before execution. */
public class MappingInvalidException extends SdhException {

    public MappingInvalidException(String message) {
        super(SdhErrorCode.MAPPING_INVALID, message);
    }
}
