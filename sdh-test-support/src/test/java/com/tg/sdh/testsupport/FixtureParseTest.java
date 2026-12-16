package com.tg.sdh.testsupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class FixtureParseTest {

    static final Path TESTDATA = XlsxGenerator.testDataRoot();
    static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void schemaParsesAsValidJson() {
        JsonNode node =
                MAPPER.readTree(TESTDATA.resolve("schemas/crm-customer-v1.json").toFile());
        assertEquals(
                "https://json-schema.org/draft/2020-12/schema",
                node.get("$schema").asString());
        assertEquals("https://schemas.tg.com/crm-customer", node.get("$id").asString());
        JsonNode props = node.get("properties");
        assertNotNull(props.get("name"));
        assertNotNull(props.get("phone"));
        assertNotNull(props.get("customerType"), "schema must use customerType, not industry (D-05)");
        assertFalse(props.has("industry"), "schema must not use 'industry' (D-05)");
    }

    @Test
    void crmAMappingParsesAsValidJson() {
        JsonNode node = MAPPER.readTree(
                TESTDATA.resolve("mappings/crm-a-customer-v1.json").toFile());
        assertEquals("crm_a_customer_mapping", node.get("mappingId").asString());
        assertEquals("CRM_A", node.get("sourceKey").get("sourceSystem").asString());
        assertEquals("customer_id", node.get("sourceKey").get("externalIdField").asString());
        assertMappingTargetsCustomerType(node);
    }

    @Test
    void crmBMappingParsesAsValidJson() {
        JsonNode node = MAPPER.readTree(
                TESTDATA.resolve("mappings/crm-b-customer-v1.json").toFile());
        assertEquals("crm_b_customer_mapping", node.get("mappingId").asString());
        assertEquals("CRM_B", node.get("sourceKey").get("sourceSystem").asString());
        assertEquals("account_no", node.get("sourceKey").get("externalIdField").asString());
        assertMappingTargetsCustomerType(node);
    }

    @Test
    void expectedCustomersParsesAsThreeElementArray() {
        JsonNode node =
                MAPPER.readTree(TESTDATA.resolve("expected/customers.json").toFile());
        assertTrue(node.isArray());
        assertEquals(3, node.size());
        for (JsonNode customer : node) {
            assertFalse(customer.path("name").asString().isBlank());
            assertFalse(customer.path("phone").asString().isBlank());
            assertTrue(customer.has("customerType"), "expected row must have customerType");
            assertFalse(customer.has("industry"), "expected row must not have 'industry' (D-05)");
        }
    }

    @Test
    void expectedCustomersValuesSatisfySchemaEnums() {
        JsonNode expected =
                MAPPER.readTree(TESTDATA.resolve("expected/customers.json").toFile());
        for (JsonNode c : expected) {
            String ct = c.path("customerType").asString(null);
            assertTrue(
                    ct == null || ct.equals("企业") || ct.equals("个人"),
                    "customerType must be 企业, 个人 or null, got: " + ct);
            String cl = c.path("customerLevel").asString(null);
            assertTrue(
                    cl == null || cl.equals("A") || cl.equals("B") || cl.equals("C"),
                    "customerLevel must be A, B, C or null, got: " + cl);
        }
    }

    private static void assertMappingTargetsCustomerType(JsonNode mapping) {
        boolean found = false;
        for (JsonNode field : mapping.get("mappings")) {
            if ("customerType".equals(field.path("targetField").asString())) {
                found = true;
                assertEquals(
                        "FAIL",
                        field.path("parameters").path("onUnmapped").asString(),
                        "ENUM_MAPPING for customerType must set onUnmapped=FAIL (D-08)");
            }
        }
        assertTrue(found, "mapping must have a field targeting customerType (D-05)");
    }
}
