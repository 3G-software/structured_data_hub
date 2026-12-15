package com.tg.sdh.testsupport;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * Generates .xlsx test fixtures from canonical CSV source files (D-19).
 *
 * <p>Run from the project root: {@code mvn -pl sdh-test-support exec:java}
 */
public final class XlsxGenerator {

    private XlsxGenerator() {}

    public static void main(String[] args) throws IOException {
        generate();
        System.out.println("XlsxGenerator done.");
    }

    public static void generate() throws IOException {
        Path root = testDataRoot();

        convertAll(root.resolve("crm-a"), "Customers", "mobile");
        convertAll(root.resolve("crm-b"), "AccountList", "phone_number");

        writeCsvToXlsx(
                root.resolve("crm-a/customers.csv"),
                root.resolve("crm-a/customers-numeric-phone.xlsx"),
                "Customers",
                "mobile",
                true);

        System.out.println("XlsxGenerator done.");
    }

    /** Resolve testdata whether the JVM runs from the repo root or a module directory. */
    static Path testDataRoot() {
        Path local = Paths.get("testdata");
        if (Files.isDirectory(local)) {
            return local;
        }
        Path fromModule = Paths.get("..", "testdata");
        if (Files.isDirectory(fromModule)) {
            return fromModule.toAbsolutePath().normalize();
        }
        throw new IllegalStateException("testdata/ directory not found (looked in " + local.toAbsolutePath() + " and "
                + fromModule.toAbsolutePath() + ")");
    }

    private static void convertAll(Path dir, String sheetName, String phoneColumn) throws IOException {
        List<Path> csvs;
        try (var stream = Files.list(dir)) {
            csvs = stream.filter(p -> p.getFileName().toString().endsWith(".csv"))
                    .toList();
        }
        for (Path csv : csvs) {
            String name = csv.getFileName().toString();
            Path xlsx = csv.resolveSibling(name.substring(0, name.length() - ".csv".length()) + ".xlsx");
            writeCsvToXlsx(csv, xlsx, sheetName, phoneColumn, false);
        }
    }

    private static void writeCsvToXlsx(
            Path csvPath, Path xlsxPath, String sheetName, String phoneColumn, boolean phoneAsNumeric)
            throws IOException {

        try (Reader reader = Files.newBufferedReader(csvPath, StandardCharsets.UTF_8);
                CSVParser parser = CSVFormat.DEFAULT
                        .builder()
                        .setHeader()
                        .setSkipHeaderRecord(true)
                        .build()
                        .parse(reader);
                XSSFWorkbook wb = new XSSFWorkbook()) {

            Sheet sheet = wb.createSheet(sheetName);

            List<String> headers = parser.getHeaderNames();
            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < headers.size(); i++) {
                headerRow.createCell(i).setCellValue(headers.get(i));
            }

            int rowNum = 1;
            for (CSVRecord record : parser) {
                if (record.stream().allMatch(String::isBlank)) {
                    continue;
                }
                Row row = sheet.createRow(rowNum++);
                for (int i = 0; i < headers.size(); i++) {
                    String col = headers.get(i);
                    String val = i < record.size() ? record.get(i) : "";
                    Cell cell = row.createCell(i);
                    if (phoneAsNumeric && col.equals(phoneColumn) && !val.isBlank()) {
                        try {
                            cell.setCellValue(Double.parseDouble(val));
                        } catch (NumberFormatException e) {
                            cell.setCellValue(val);
                        }
                    } else {
                        cell.setCellValue(val);
                    }
                }
            }

            try (var out = Files.newOutputStream(xlsxPath)) {
                wb.write(out);
            }
            System.out.println("  wrote " + xlsxPath);
        }
    }
}
