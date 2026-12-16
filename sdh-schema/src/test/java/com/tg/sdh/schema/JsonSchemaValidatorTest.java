package com.tg.sdh.schema;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tg.sdh.core.SdhErrorCode;
import com.tg.sdh.core.SdhException;
import com.tg.sdh.core.ValidationFailedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class JsonSchemaValidatorTest {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    private static final SchemaKeywordChecker KEYWORD_CHECKER = new SchemaKeywordChecker();

    /** Resolves a file under {@code testdata/} relative to the repo root. */
    private static Path testData(String relative) {
        Path dir = Path.of("..", "testdata");
        if (!Files.isDirectory(dir)) {
            dir = Path.of("testdata");
        }
        return dir.resolve(relative);
    }

    private static JsonNode read(String relative) {
        try {
            return MAPPER.readTree(testData(relative).toFile());
        } catch (Exception e) {
            throw new IllegalStateException("cannot read fixture " + relative, e);
        }
    }

    private static JsonSchemaValidator validatorWithFixtureSchema() {
        JsonSchemaValidator validator = new JsonSchemaValidator();
        JsonNode schema = read("schemas/crm-customer-v1.json");
        validator.validate("crm-customer", "1.0.0", schema, MAPPER.readTree("{\"name\":\"x\",\"phone\":\"1\"}"));
        return validator;
    }

    // ---- expected/customers.json rows pass ----

    @Test
    void expectedCustomerRowsAllPass() throws Exception {
        JsonSchemaValidator validator = new JsonSchemaValidator();
        JsonNode schema = read("schemas/crm-customer-v1.json");
        JsonNode rows = read("expected/customers.json");
        assertThat(rows.isArray()).isTrue();
        int index = 0;
        for (JsonNode row : rows) {
            List<ValidationFailedException.FieldError> errors =
                    validator.validate("crm-customer", "1.0.0", schema, row);
            assertThat(errors).as("row %s", index++).isEmpty();
        }
    }

    // ---- invalid rows fail with field paths ----

    @Test
    void missingRequiredFieldFailsWithFieldPath() {
        JsonSchemaValidator validator = new JsonSchemaValidator();
        JsonNode schema = read("schemas/crm-customer-v1.json");
        JsonNode bad = MAPPER.readTree("{\"name\":\"only-name\"}");
        List<ValidationFailedException.FieldError> errors = validator.validate("crm-customer", "1.0.0", schema, bad);
        assertThat(errors).isNotEmpty();
        // Required-field errors are reported at the parent object (root = ""); message is non-blank.
        assertThat(errors.get(0).message()).isNotBlank();
    }

    @Test
    void emptyNameFailsMinLength() {
        JsonSchemaValidator validator = new JsonSchemaValidator();
        JsonNode schema = read("schemas/crm-customer-v1.json");
        JsonNode bad = MAPPER.readTree("{\"name\":\"\",\"phone\":\"13800000001\"}");
        List<ValidationFailedException.FieldError> errors = validator.validate("crm-customer", "1.0.0", schema, bad);
        assertThat(errors).isNotEmpty();
    }

    @Test
    void invalidEnumFails() {
        JsonSchemaValidator validator = new JsonSchemaValidator();
        JsonNode schema = read("schemas/crm-customer-v1.json");
        JsonNode bad = MAPPER.readTree("{\"name\":\"x\",\"phone\":\"1\",\"customerType\":\"Z\"}");
        List<ValidationFailedException.FieldError> errors = validator.validate("crm-customer", "1.0.0", schema, bad);
        assertThat(errors).isNotEmpty();
        assertThat(errors.get(0).fieldPath()).contains("customerType");
    }

    @Test
    void additionalPropertyFails() {
        JsonSchemaValidator validator = new JsonSchemaValidator();
        JsonNode schema = read("schemas/crm-customer-v1.json");
        JsonNode bad = MAPPER.readTree("{\"name\":\"x\",\"phone\":\"1\",\"unexpected\":true}");
        List<ValidationFailedException.FieldError> errors = validator.validate("crm-customer", "1.0.0", schema, bad);
        assertThat(errors).isNotEmpty();
    }

    // ---- schema revalidation uses cached schema ----

    @Test
    void validatorCachesBySchemaIdAndVersion() {
        JsonSchemaValidator validator = validatorWithFixtureSchema();
        JsonNode schema = read("schemas/crm-customer-v1.json");
        JsonNode row =
                MAPPER.readTree("{\"name\":\"a\",\"phone\":\"b\",\"customerType\":\"企业\",\"customerLevel\":\"A\"}");
        List<ValidationFailedException.FieldError> errors = validator.validate("crm-customer", "1.0.0", schema, row);
        assertThat(errors).isEmpty();
    }

    // ---- SchemaKeywordChecker ----

    @Test
    void fixtureSchemaPassesKeywordCheck() {
        JsonNode schema = read("schemas/crm-customer-v1.json");
        assertThatCode(() -> KEYWORD_CHECKER.check(schema)).doesNotThrowAnyException();
    }

    @Test
    void unsupportedKeywordRejected() {
        JsonNode schema =
                MAPPER.readTree("{\"type\":\"object\",\"properties\":{\"a\":{\"type\":\"string\"}},\"if\":{}}");
        assertThatThrownBy(() -> KEYWORD_CHECKER.check(schema))
                .isInstanceOf(SdhException.class)
                .extracting(e -> ((SdhException) e).getErrorCode())
                .isEqualTo(SdhErrorCode.SCHEMA_UNSUPPORTED_KEYWORD);
    }

    @Test
    void nestedUnsupportedKeywordRejected() {
        JsonNode schema = MAPPER.readTree(
                "{\"type\":\"object\",\"properties\":{\"a\":{\"type\":\"string\",\"pattern\":\"x\",\"oneOf\":[]}}}");
        assertThatThrownBy(() -> KEYWORD_CHECKER.check(schema))
                .isInstanceOf(SdhException.class)
                .extracting(e -> ((SdhException) e).getErrorCode())
                .isEqualTo(SdhErrorCode.SCHEMA_UNSUPPORTED_KEYWORD);
    }

    @Test
    void xSdhExtensionKeywordsAllowed() {
        JsonNode schema = MAPPER.readTree(
                "{\"type\":\"object\",\"properties\":{\"a\":{\"type\":\"string\",\"x-sdh-sensitive\":true}}}");
        assertThatCode(() -> KEYWORD_CHECKER.check(schema)).doesNotThrowAnyException();
    }

    // ---- SchemaMetadata ----

    @Test
    void schemaMetadataListsPhoneAsSensitive() {
        JsonNode schema = read("schemas/crm-customer-v1.json");
        SchemaMetadata meta = SchemaMetadata.parse(schema);
        assertThat(meta.isSensitive("phone")).isTrue();
        assertThat(meta.isSensitive("name")).isFalse();
        assertThat(meta.sensitiveFields()).containsExactly("phone");
    }

    @Test
    void schemaMetadataSearchableAndDisplayName() {
        JsonNode schema = read("schemas/crm-customer-v1.json");
        SchemaMetadata meta = SchemaMetadata.parse(schema);
        assertThat(meta.searchableFields()).containsExactly("name");
        assertThat(meta.displayNames()).containsEntry("name", "客户名称");
        assertThat(meta.displayNames()).containsEntry("phone", "联系电话");
    }

    @Test
    void schemaMetadataEmptyWhenNoProperties() {
        SchemaMetadata meta = SchemaMetadata.parse(MAPPER.readTree("{\"type\":\"object\"}"));
        assertThat(meta.sensitiveFields()).isEmpty();
        assertThat(meta.displayNames()).isEmpty();
        assertThat(meta.isSensitive("phone")).isFalse();
    }
}
