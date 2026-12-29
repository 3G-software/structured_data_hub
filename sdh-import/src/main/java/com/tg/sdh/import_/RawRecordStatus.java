package com.tg.sdh.import_;

/**
 * Processing status of a raw record in an import batch.
 *
 * <p>RECEIVED: saved but not yet processed. SUCCEEDED: mapping and writing succeeded. FAILED:
 * processing failed (mapping, validation, write). SKIPPED: blank or not applicable row (design
 * §6.3).
 */
public enum RawRecordStatus {
    RECEIVED,
    SUCCEEDED,
    FAILED,
    SKIPPED
}
