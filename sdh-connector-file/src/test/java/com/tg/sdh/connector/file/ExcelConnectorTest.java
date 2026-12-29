package com.tg.sdh.connector.file;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tg.sdh.core.spi.SourceRow;
import java.io.InputStream;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class ExcelConnectorTest {

    @Test
    void readExcelWithHeaders() throws Exception {
        ExcelConnector connector = new ExcelConnector("Customers");
        InputStream input = getClass().getResourceAsStream("/fixtures/crm-a-customers.xlsx");

        List<SourceRow> rows = connector.readStream(input).collect(Collectors.toList());

        assertThat(rows).hasSize(3);
        assertThat(rows.get(0).rowNumber()).isEqualTo(1);
        assertThat(rows.get(0).fields()).containsKeys("customer_id", "customer_name", "mobile", "customer_type");
        assertThat(rows.get(0).fields().get("customer_id")).isEqualTo("A10001");
        assertThat(rows.get(0).fields().get("customer_name")).isEqualTo("张三科技有限公司");
    }

    @Test
    void readNumericPhoneAsString() throws Exception {
        ExcelConnector connector = new ExcelConnector("Customers");
        InputStream input = getClass().getResourceAsStream("/fixtures/crm-a-customers-numeric-phone.xlsx");

        List<SourceRow> rows = connector.readStream(input).collect(Collectors.toList());

        assertThat(rows).isNotEmpty();
        // DataFormatter converts numeric phone to string
        assertThat(rows.get(0).fields().get("mobile")).isEqualTo("13800000001");
    }

    @Test
    void sheetNotFound() throws Exception {
        ExcelConnector connector = new ExcelConnector("NonExistent");
        InputStream input = getClass().getResourceAsStream("/fixtures/crm-a-customers.xlsx");

        assertThatThrownBy(() -> connector.readStream(input).collect(Collectors.toList()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not found");
    }
}
