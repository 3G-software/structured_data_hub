package com.tg.sdh.mapping;

import static org.assertj.core.api.Assertions.assertThat;

import com.tg.sdh.schema.SchemaDefinition;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * M2-07 – core claim at mapping level.
 *
 * <p>CRM A and CRM B CSV fixtures go through their respective Mapping Definitions and the
 * Normalization Engine, and the resulting business fields must equal
 * {@code testdata/expected/customers.json}.
 */
class MappingClaimTest {

    private static final Path TESTDATA = Path.of("../testdata");
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final MappingEngine MAPPING_ENGINE = new DefaultMappingEngine(BuiltInTransformFunctions.registry());
    private static final NormalizationEngine NORMALIZATION_ENGINE = new DefaultNormalizationEngine();

    private static MappingDefinition crmAMapping;
    private static MappingDefinition crmBMapping;
    private static NormalizationContext normCtx;
    private static List<Map<String, Object>> expectedCustomers;

    @BeforeAll
    static void loadFixtures() throws Exception {
        crmAMapping = MAPPER.readValue(
                TESTDATA.resolve("mappings/crm-a-customer-v1.json").toFile(), MappingDefinition.class);

        crmBMapping = MAPPER.readValue(
                TESTDATA.resolve("mappings/crm-b-customer-v1.json").toFile(), MappingDefinition.class);

        JsonNode schemaDef =
                MAPPER.readTree(TESTDATA.resolve("schemas/crm-customer-v1.json").toFile());
        SchemaDefinition schema = SchemaDefinition.draft(
                        null, "CRM", "crm.customer", "CRM Customer", "1.0.0", schemaDef)
                .publish(Instant.now());
        normCtx = new NormalizationContext(schema);

        List<Map<String, Object>> rows = new ArrayList<>();
        JsonNode expectedJson =
                MAPPER.readTree(TESTDATA.resolve("expected/customers.json").toFile());
        for (JsonNode node : expectedJson) {
            @SuppressWarnings("unchecked")
            Map<String, Object> row = MAPPER.convertValue(node, Map.class);
            rows.add(row);
        }
        expectedCustomers = rows;
    }

    @Test
    void crmACsvMapsToStandardCustomers() throws Exception {
        List<Map<String, Object>> results = mapCsv(TESTDATA.resolve("crm-a/customers.csv"), crmAMapping);

        assertThat(results).hasSize(3);
        assertCustomerBusinessFieldsMatchExpected(results, "CRM_A");
    }

    @Test
    void crmBCsvMapsToStandardCustomers() throws Exception {
        List<Map<String, Object>> results = mapCsv(TESTDATA.resolve("crm-b/customers.csv"), crmBMapping);

        assertThat(results).hasSize(3);
        assertCustomerBusinessFieldsMatchExpected(results, "CRM_B");
    }

    @Test
    void crmAAndCrmBProduceSameBusinessFields() throws Exception {
        List<Map<String, Object>> crmAResults = mapCsv(TESTDATA.resolve("crm-a/customers.csv"), crmAMapping);
        List<Map<String, Object>> crmBResults = mapCsv(TESTDATA.resolve("crm-b/customers.csv"), crmBMapping);

        List<Map<String, Object>> aFields = extractBusinessFields(crmAResults);
        List<Map<String, Object>> bFields = extractBusinessFields(crmBResults);

        sortByName(aFields);
        sortByName(bFields);

        assertThat(aFields).isEqualTo(bFields);
    }

    @Test
    void crmAExternalIdsAreA10001Through10003() throws Exception {
        List<String> externalIds = externalIds(TESTDATA.resolve("crm-a/customers.csv"), crmAMapping);
        assertThat(externalIds).containsExactlyInAnyOrder("A10001", "A10002", "A10003");
    }

    @Test
    void crmBExternalIdsAreB20001Through20003() throws Exception {
        List<String> externalIds = externalIds(TESTDATA.resolve("crm-b/customers.csv"), crmBMapping);
        assertThat(externalIds).containsExactlyInAnyOrder("B20001", "B20002", "B20003");
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private List<Map<String, Object>> mapCsv(Path csvPath, MappingDefinition def) throws Exception {
        List<Map<String, Object>> results = new ArrayList<>();
        try (CSVParser parser = CSVParser.parse(
                csvPath.toFile(),
                java.nio.charset.StandardCharsets.UTF_8,
                CSVFormat.DEFAULT
                        .builder()
                        .setHeader()
                        .setSkipHeaderRecord(true)
                        .build())) {
            for (CSVRecord record : parser) {
                Map<String, Object> source = new java.util.LinkedHashMap<>();
                record.toMap().forEach(source::put);

                MappingResult mappingResult = MAPPING_ENGINE.map(source, def);
                assertThat(mappingResult.errors())
                        .as("Mapping row %d should have no errors", record.getRecordNumber())
                        .isEmpty();

                NormalizeResult normResult = NORMALIZATION_ENGINE.normalize(mappingResult.payload(), normCtx);
                assertThat(normResult.errors())
                        .as("Normalization row %d should have no errors", record.getRecordNumber())
                        .isEmpty();

                results.add(normResult.payload());
            }
        }
        return results;
    }

    private List<String> externalIds(Path csvPath, MappingDefinition def) throws Exception {
        List<String> ids = new ArrayList<>();
        try (CSVParser parser = CSVParser.parse(
                csvPath.toFile(),
                java.nio.charset.StandardCharsets.UTF_8,
                CSVFormat.DEFAULT
                        .builder()
                        .setHeader()
                        .setSkipHeaderRecord(true)
                        .build())) {
            for (CSVRecord record : parser) {
                Map<String, Object> source = new java.util.LinkedHashMap<>();
                record.toMap().forEach(source::put);
                MappingResult result = MAPPING_ENGINE.map(source, def);
                ids.add(result.externalId());
            }
        }
        return ids;
    }

    private void assertCustomerBusinessFieldsMatchExpected(List<Map<String, Object>> results, String source) {
        List<Map<String, Object>> businessFields = extractBusinessFields(results);
        List<Map<String, Object>> expectedFields = extractBusinessFields(expectedCustomers);
        sortByName(businessFields);
        sortByName(expectedFields);
        assertThat(businessFields)
                .as("Business fields from %s must match expected/customers.json", source)
                .isEqualTo(expectedFields);
    }

    private static List<Map<String, Object>> extractBusinessFields(List<Map<String, Object>> rows) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> fields = new java.util.LinkedHashMap<>();
            fields.put("name", row.get("name"));
            fields.put("phone", row.get("phone"));
            fields.put("customerType", row.get("customerType"));
            fields.put("customerLevel", row.get("customerLevel"));
            fields.put("ownerName", row.get("ownerName"));
            result.add(fields);
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private static void sortByName(List<Map<String, Object>> rows) {
        rows.sort(Comparator.comparing(r -> (String) r.get("name")));
    }
}
