package com.tg.sdh.import_;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class DataImportServiceTest {

    private final DataImportService service = new DefaultDataImportService();

    @Test
    void emptyStreamCreatesSuccessBatch() {
        ImportRequest request = ImportRequest.of("tenant1", "CRM_A", "m1", "1.0.0", "s1", "1.0.0", Stream.empty());

        ImportBatch batch = service.importData(request);

        assertThat(batch.status()).isEqualTo(ImportBatchStatus.SUCCESS);
        assertThat(batch.totalRecords()).isEqualTo(0);
        assertThat(batch.isTerminal()).isTrue();
    }

    @Test
    void batchIdIsUnique() {
        ImportRequest request1 = ImportRequest.of("tenant1", "CRM_A", "m1", "1.0.0", "s1", "1.0.0", Stream.empty());
        ImportRequest request2 = ImportRequest.of("tenant1", "CRM_A", "m1", "1.0.0", "s1", "1.0.0", Stream.empty());

        ImportBatch batch1 = service.importData(request1);
        ImportBatch batch2 = service.importData(request2);

        assertThat(batch1.id()).isNotEqualTo(batch2.id());
    }

    @Test
    void batchRecordsMappingAndSchemaVersions() {
        ImportRequest request =
                ImportRequest.of("tenant1", "CRM_A", "mapping-id", "2.3.4", "schema-id", "1.0.0", Stream.empty());

        ImportBatch batch = service.importData(request);

        assertThat(batch.mappingId()).isEqualTo("mapping-id");
        assertThat(batch.mappingVersion()).isEqualTo("2.3.4");
        assertThat(batch.schemaId()).isEqualTo("schema-id");
        assertThat(batch.schemaVersion()).isEqualTo("1.0.0");
    }
}
