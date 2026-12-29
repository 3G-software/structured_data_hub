package com.tg.sdh.import_;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ImportBatchTest {

    @Test
    void pendingBatchCreation() {
        ImportBatch batch = ImportBatch.pending("b1", "tenant1", "CRM_A", "m1", "1.0.0", "s1", "1.0.0");

        assertThat(batch.status()).isEqualTo(ImportBatchStatus.PENDING);
        assertThat(batch.totalRecords()).isEqualTo(0);
        assertThat(batch.successCount()).isEqualTo(0);
    }

    @Test
    void transitionToRunning() {
        ImportBatch batch = ImportBatch.pending("b1", "tenant1", "CRM_A", "m1", "1.0.0", "s1", "1.0.0");

        ImportBatch running = batch.toRunning();

        assertThat(running.status()).isEqualTo(ImportBatchStatus.RUNNING);
    }

    @Test
    void cannotTransitionFromNonPendingToRunning() {
        ImportBatch batch = ImportBatch.pending("b1", "tenant1", "CRM_A", "m1", "1.0.0", "s1", "1.0.0")
                .toRunning();

        assertThatThrownBy(batch::toRunning)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Cannot transition");
    }

    @Test
    void withCounrsUpdatesRecords() {
        ImportBatch batch = ImportBatch.pending("b1", "tenant1", "CRM_A", "m1", "1.0.0", "s1", "1.0.0")
                .toRunning();

        ImportBatch updated = batch.withCounts(10, 7, 2, 1);

        assertThat(updated.totalRecords()).isEqualTo(10);
        assertThat(updated.successCount()).isEqualTo(7);
        assertThat(updated.failureCount()).isEqualTo(2);
        assertThat(updated.skippedCount()).isEqualTo(1);
    }

    @Test
    void successTerminalWhenAllSucceeded() {
        ImportBatch batch = ImportBatch.pending("b1", "tenant1", "CRM_A", "m1", "1.0.0", "s1", "1.0.0")
                .toRunning()
                .withCounts(5, 5, 0, 0)
                .toTerminal();

        assertThat(batch.status()).isEqualTo(ImportBatchStatus.SUCCESS);
        assertThat(batch.isTerminal()).isTrue();
    }

    @Test
    void partialSuccessWhenSomeFailed() {
        ImportBatch batch = ImportBatch.pending("b1", "tenant1", "CRM_A", "m1", "1.0.0", "s1", "1.0.0")
                .toRunning()
                .withCounts(5, 3, 2, 0)
                .toTerminal();

        assertThat(batch.status()).isEqualTo(ImportBatchStatus.PARTIAL_SUCCESS);
    }

    @Test
    void failedTerminalWhenNoneSucceeded() {
        ImportBatch batch = ImportBatch.pending("b1", "tenant1", "CRM_A", "m1", "1.0.0", "s1", "1.0.0")
                .toRunning()
                .withCounts(5, 0, 5, 0)
                .toTerminal();

        assertThat(batch.status()).isEqualTo(ImportBatchStatus.FAILED);
    }

    @Test
    void successTerminalWhenEmpty() {
        ImportBatch batch = ImportBatch.pending("b1", "tenant1", "CRM_A", "m1", "1.0.0", "s1", "1.0.0")
                .toRunning()
                .withCounts(0, 0, 0, 0)
                .toTerminal();

        assertThat(batch.status()).isEqualTo(ImportBatchStatus.SUCCESS);
    }
}
