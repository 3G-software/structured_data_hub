package com.tg.sdh.connector.file;

import com.tg.sdh.core.spi.Connector;
import com.tg.sdh.core.spi.SourceRow;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CsvConnector implements Connector {
    private static final Logger log = LoggerFactory.getLogger(CsvConnector.class);

    private final CSVFormat csvFormat;

    public CsvConnector() {
        this.csvFormat = CSVFormat.DEFAULT
                .withFirstRecordAsHeader()
                .withAllowMissingColumnNames()
                .withTrim();
    }

    public CsvConnector(CSVFormat csvFormat) {
        this.csvFormat = csvFormat;
    }

    @Override
    public Stream<SourceRow> rows(ConnectorContext context) {
        throw new UnsupportedOperationException("Use readStream instead");
    }

    public Stream<SourceRow> readStream(InputStream input) {
        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8), 8192);
            CSVParser parser = csvFormat.parse(reader);
            Iterator<CSVRecord> iterator = parser.iterator();

            return StreamSupport.stream(new CsvRecordSpliterator(iterator, parser, reader), false)
                    .onClose(() -> {
                        try {
                            parser.close();
                            reader.close();
                        } catch (Exception e) {
                            log.error("Error closing CSV parser", e);
                        }
                    });
        } catch (Exception e) {
            log.error("Error reading CSV file", e);
            throw new RuntimeException("Failed to read CSV file", e);
        }
    }

    private static class CsvRecordSpliterator extends java.util.Spliterators.AbstractSpliterator<SourceRow> {
        private final Iterator<CSVRecord> recordIterator;
        private final CSVParser parser;
        private final BufferedReader reader;
        private List<String> headers;

        CsvRecordSpliterator(Iterator<CSVRecord> recordIterator, CSVParser parser, BufferedReader reader) {
            super(Long.MAX_VALUE, java.util.Spliterator.ORDERED);
            this.recordIterator = recordIterator;
            this.parser = parser;
            this.reader = reader;
            this.headers = new ArrayList<>(parser.getHeaderMap().keySet());
        }

        @Override
        public boolean tryAdvance(java.util.function.Consumer<? super SourceRow> action) {
            if (!recordIterator.hasNext()) {
                return false;
            }

            CSVRecord record = recordIterator.next();
            int rowNumber = (int) record.getRecordNumber();

            Map<String, Object> rowData = new LinkedHashMap<>();

            for (String header : headers) {
                String value = record.get(header);
                rowData.put(header, value);
            }

            SourceRow sourceRow = new SourceRow(rowNumber, rowData);
            action.accept(sourceRow);
            return true;
        }
    }
}
