package com.tg.sdh.import_;

/**
 * Status of an import batch through its lifecycle.
 *
 * <p>PENDING: batch created, not yet started. RUNNING: import in progress. SUCCESS: all records
 * succeeded. PARTIAL_SUCCESS: some records succeeded, some failed. FAILED: all records failed.
 * CANCELLED: import aborted before completion.
 */
public enum ImportBatchStatus {
    PENDING,
    RUNNING,
    SUCCESS,
    PARTIAL_SUCCESS,
    FAILED,
    CANCELLED
}
