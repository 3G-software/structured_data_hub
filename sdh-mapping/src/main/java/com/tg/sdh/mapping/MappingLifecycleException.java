package com.tg.sdh.mapping;

import com.tg.sdh.core.SdhErrorCode;
import com.tg.sdh.core.SdhException;

/**
 * Thrown when a {@link MappingDefinition} lifecycle operation is invalid, e.g. editing a
 * PUBLISHED mapping or publishing a DEPRECATED one.
 */
public class MappingLifecycleException extends SdhException {

    public MappingLifecycleException(String message) {
        super(SdhErrorCode.MAPPING_IMMUTABLE, message);
    }
}
