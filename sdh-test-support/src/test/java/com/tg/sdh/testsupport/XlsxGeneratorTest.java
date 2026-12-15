package com.tg.sdh.testsupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class XlsxGeneratorTest {

    static final Path TESTDATA = XlsxGenerator.testDataRoot();

    @BeforeAll
    static void generate() throws IOException {
        // generator writes relative to the project root; resolve from this module's parent
        XlsxGenerator.generate();
    }

    @Test
    void crmACustomersXlsxHasThreeDataRowsAndExpectedHeaders() throws IOException {
        Path xlsx = TESTDATA.resolve("crm-a/customers.xlsx");
        assertTrue(Files.exists(xlsx), "crm-a/customers.xlsx not generated");
        try (Workbook wb = new XSSFWorkbook(Files.newInputStream(xlsx))) {
            Sheet sheet = wb.getSheet("Customers");
            assertSheet(
                    sheet,
                    "Customers",
                    3,
                    List.of("customer_id", "customer_name", "mobile", "customer_type", "customer_level", "sales_name"));
        }
    }

    @Test
    void crmBCustomersXlsxHasThreeDataRowsAndExpectedHeaders() throws IOException {
        Path xlsx = TESTDATA.resolve("crm-b/customers.xlsx");
        assertTrue(Files.exists(xlsx), "crm-b/customers.xlsx not generated");
        try (Workbook wb = new XSSFWorkbook(Files.newInputStream(xlsx))) {
            Sheet sheet = wb.getSheet("AccountList");
            assertSheet(
                    sheet,
                    "AccountList",
                    3,
                    List.of("account_no", "company", "phone_number", "business_type", "grade", "account_manager"));
        }
    }

    @Test
    void numericPhoneXlsxPhoneReadBackAsStringViaDataFormatter() throws IOException {
        Path xlsx = TESTDATA.resolve("crm-a/customers-numeric-phone.xlsx");
        assertTrue(Files.exists(xlsx), "crm-a/customers-numeric-phone.xlsx not generated");
        try (Workbook wb = new XSSFWorkbook(Files.newInputStream(xlsx))) {
            Sheet sheet = wb.getSheet("Customers");
            DataFormatter fmt = new DataFormatter();
            // find mobile column index
            Row header = sheet.getRow(0);
            int mobileIdx = -1;
            for (int i = 0; i < header.getLastCellNum(); i++) {
                if ("mobile".equals(header.getCell(i).getStringCellValue())) {
                    mobileIdx = i;
                    break;
                }
            }
            assertTrue(mobileIdx >= 0, "mobile column not found");
            // verify DataFormatter reads numeric cell as a plain number string
            String val = fmt.formatCellValue(sheet.getRow(1).getCell(mobileIdx));
            // must contain 11 digits without scientific notation
            assertTrue(val.matches("\\d{11}"), "expected 11-digit phone, got: " + val);
        }
    }

    private static void assertSheet(
            Sheet sheet, String expectedName, int expectedDataRows, List<String> expectedHeaders) {
        assertEquals(expectedName, sheet.getSheetName());
        Row headerRow = sheet.getRow(0);
        List<String> actualHeaders = new ArrayList<>();
        for (int i = 0; i < headerRow.getLastCellNum(); i++) {
            actualHeaders.add(headerRow.getCell(i).getStringCellValue());
        }
        assertEquals(expectedHeaders, actualHeaders);
        // count non-blank data rows
        int dataRows = 0;
        for (int r = 1; r <= sheet.getLastRowNum(); r++) {
            Row row = sheet.getRow(r);
            if (row != null
                    && row.getCell(0) != null
                    && !row.getCell(0).getStringCellValue().isBlank()) {
                dataRows++;
            }
        }
        assertEquals(expectedDataRows, dataRows);
    }
}
