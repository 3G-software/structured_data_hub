package com.tg.sdh.connector.file;

import static org.assertj.core.api.Assertions.assertThat;

import com.tg.sdh.core.spi.SourceRow;
import java.io.InputStream;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class CsvConnectorTest {

    @Test
    void readCsvWithHeaders() throws Exception {
        CsvConnector connector = new CsvConnector();
        InputStream input = getClass().getResourceAsStream("/fixtures/crm-a-customers.csv");

        List<SourceRow> rows = connector.readStream(input).collect(Collectors.toList());

        assertThat(rows).hasSize(3);
        assertThat(rows.get(0).rowNumber()).isEqualTo(1);
        assertThat(rows.get(0).fields()).containsKeys("customer_id", "customer_name", "mobile", "customer_type");
        assertThat(rows.get(0).fields().get("customer_id")).isEqualTo("A10001");
        assertThat(rows.get(0).fields().get("customer_name")).isEqualTo("张三科技有限公司");
    }

    @Test
    void rowNumbersAreOneIndexed() throws Exception {
        CsvConnector connector = new CsvConnector();
        InputStream input = getClass().getResourceAsStream("/fixtures/crm-a-customers.csv");

        List<SourceRow> rows = connector.readStream(input).collect(Collectors.toList());

        assertThat(rows.get(0).rowNumber()).isEqualTo(1);
        assertThat(rows.get(1).rowNumber()).isEqualTo(2);
        assertThat(rows.get(2).rowNumber()).isEqualTo(3);
    }

    @Test
    void crmBCustomers() throws Exception {
        CsvConnector connector = new CsvConnector();
        InputStream input = getClass().getResourceAsStream("/fixtures/crm-b-customers.csv");

        List<SourceRow> rows = connector.readStream(input).collect(Collectors.toList());

        assertThat(rows).hasSize(3);
        assertThat(rows.get(0).fields()).containsKey("account_no");
        assertThat(rows.get(0).fields().get("account_no")).isEqualTo("B20001");
    }
}
