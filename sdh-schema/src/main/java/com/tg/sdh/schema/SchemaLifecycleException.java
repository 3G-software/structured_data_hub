package com.tg.sdh.schema;

import com.tg.sdh.core.SdhErrorCode;
import com.tg.sdh.core.SdhException;

/** Schema lifecycle violation (edit after publish, publish of a non-DRAFT schema). */
public class SchemaLifecycleException extends SdhException {

    public SchemaLifecycleException(String message) {
        super(SdhErrorCode.SCHEMA_IMMUTABLE, message);
    }
}
