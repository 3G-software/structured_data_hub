package com.tg.sdh.connector.file;

import com.tg.sdh.core.spi.Connector;
import com.tg.sdh.core.spi.SourceRow;
import java.io.InputStream;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ExcelConnector implements Connector {
    private static final Logger log = LoggerFactory.getLogger(ExcelConnector.class);

    private final String sheetName;

    public ExcelConnector(String sheetName) {
        this.sheetName = sheetName;
    }

    @Override
    public Stream<SourceRow> rows(ConnectorContext context) {
        throw new UnsupportedOperationException("Use readStream instead");
    }

    public Stream<SourceRow> readStream(InputStream input) {
        return readStream(input, sheetName);
    }

    public Stream<SourceRow> readStream(InputStream input, String sheet) {
        try {
            Workbook workbook = WorkbookFactory.create(input);
            Sheet worksheet = workbook.getSheet(sheet);
            if (worksheet == null) {
                log.error("Sheet '{}' not found in workbook", sheet);
                throw new IllegalArgumentException("Sheet '" + sheet + "' not found");
            }

            Iterator<Row> rowIterator = worksheet.iterator();
            DataFormatter formatter = new DataFormatter();

            return StreamSupport.stream(new RowIterableSpliterator(rowIterator, formatter), false)
                    .onClose(() -> {
                        try {
                            workbook.close();
                        } catch (Exception e) {
                            log.error("Error closing workbook", e);
                        }
                    });
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error reading Excel file", e);
            throw new RuntimeException("Failed to read Excel file", e);
        }
    }

    private static class RowIterableSpliterator extends java.util.Spliterators.AbstractSpliterator<SourceRow> {
        private final Iterator<Row> rowIterator;
        private final DataFormatter formatter;
        private int rowNumber = 0;
        private String[] headers = null;

        RowIterableSpliterator(Iterator<Row> rowIterator, DataFormatter formatter) {
            super(Long.MAX_VALUE, java.util.Spliterator.ORDERED);
            this.rowIterator = rowIterator;
            this.formatter = formatter;
        }

        @Override
        public boolean tryAdvance(java.util.function.Consumer<? super SourceRow> action) {
            if (!rowIterator.hasNext()) {
                return false;
            }

            Row row = rowIterator.next();
            rowNumber++;

            if (headers == null) {
                headers = readHeaders(row);
                return tryAdvance(action);
            }

            Map<String, Object> rowData = new LinkedHashMap<>();
            for (int i = 0; i < headers.length; i++) {
                Object value = getCellValue(row, i);
                rowData.put(headers[i], value);
            }

            SourceRow sourceRow = new SourceRow(rowNumber - 1, rowData);
            action.accept(sourceRow);
            return true;
        }

        private String[] readHeaders(Row row) {
            int cellCount = row.getLastCellNum();
            String[] headers = new String[cellCount];
            for (int i = 0; i < cellCount; i++) {
                headers[i] = formatter.formatCellValue(row.getCell(i));
            }
            return headers;
        }

        private Object getCellValue(Row row, int cellIndex) {
            if (row == null) {
                return null;
            }
            return formatter.formatCellValue(row.getCell(cellIndex));
        }
    }
}
