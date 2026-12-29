package com.tg.sdh.mapping;

import static org.assertj.core.api.Assertions.assertThat;

import com.tg.sdh.core.SdhErrorCode;
import com.tg.sdh.schema.SchemaDefinition;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

class NormalizationEngineTest {

    private static final NormalizationEngine ENGINE = new DefaultNormalizationEngine();
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static NormalizationContext ctx;

    @BeforeAll
    static void buildSchema() {
        // Build a schema with one field per type variation for coercion tests
        ObjectNode props = MAPPER.createObjectNode();
        props.putObject("numberField").put("type", "number");
        props.putObject("integerField").put("type", "integer");
        props.putObject("booleanField").put("type", "boolean");
        props.putObject("stringField").put("type", "string");

        // nullable: ["string", "null"]
        ObjectNode nullable = props.putObject("nullableField");
        nullable.putArray("type").add("string").add("null");

        ObjectNode schema = MAPPER.createObjectNode();
        schema.put("type", "object");
        schema.set("properties", props);

        SchemaDefinition schemaDef = SchemaDefinition.draft(null, "TEST", "test.entity", "Test", "1.0.0", schema)
                .publish(Instant.now());
        ctx = new NormalizationContext(schemaDef);
    }

    // ── number coercion ───────────────────────────────────────────────────────

    @Test
    void numberLikeStringCoercedToNumber() {
        Map<String, Object> input = Map.of("numberField", "123.5");
        NormalizeResult result = ENGINE.normalize(input, ctx);
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.payload().get("numberField")).isEqualTo(BigDecimal.valueOf(Double.parseDouble("123.5")));
    }

    @Test
    void invalidNumberStringProducesError() {
        Map<String, Object> input = Map.of("numberField", "not-a-number");
        NormalizeResult result = ENGINE.normalize(input, ctx);
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.errors())
                .hasSize(1)
                .first()
                .satisfies(e -> assertThat(e.errorCode()).isEqualTo(SdhErrorCode.NORMALIZATION_FAILED));
    }

    // ── integer coercion ──────────────────────────────────────────────────────

    @Test
    void integerLikeStringCoercedToLong() {
        Map<String, Object> input = Map.of("integerField", "42");
        NormalizeResult result = ENGINE.normalize(input, ctx);
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.payload().get("integerField")).isEqualTo(42L);
    }

    @Test
    void invalidIntegerStringProducesError() {
        Map<String, Object> input = Map.of("integerField", "1.5");
        NormalizeResult result = ENGINE.normalize(input, ctx);
        assertThat(result.isSuccess()).isFalse();
    }

    // ── boolean coercion ──────────────────────────────────────────────────────

    @Test
    void trueLiteralCoercedToBoolean() {
        Map<String, Object> input = Map.of("booleanField", "true");
        NormalizeResult result = ENGINE.normalize(input, ctx);
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.payload().get("booleanField")).isEqualTo(Boolean.TRUE);
    }

    @Test
    void falseLiteralCaseInsensitiveCoercedToBoolean() {
        Map<String, Object> input = Map.of("booleanField", "FALSE");
        NormalizeResult result = ENGINE.normalize(input, ctx);
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.payload().get("booleanField")).isEqualTo(Boolean.FALSE);
    }

    @Test
    void invalidBooleanStringProducesError() {
        Map<String, Object> input = Map.of("booleanField", "yes");
        NormalizeResult result = ENGINE.normalize(input, ctx);
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.errors())
                .first()
                .satisfies(e -> assertThat(e.errorCode()).isEqualTo(SdhErrorCode.NORMALIZATION_FAILED));
    }

    // ── nullable field ────────────────────────────────────────────────────────

    @Test
    void emptyStringOnNullableFieldBecomesNull() {
        Map<String, Object> input = Map.of("nullableField", "");
        NormalizeResult result = ENGINE.normalize(input, ctx);
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.payload().get("nullableField")).isNull();
    }

    @Test
    void emptyStringOnNonNullableStringFieldRemainsEmptyString() {
        Map<String, Object> input = Map.of("stringField", "");
        NormalizeResult result = ENGINE.normalize(input, ctx);
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.payload().get("stringField")).isEqualTo("");
    }

    // ── string field untouched ────────────────────────────────────────────────

    @Test
    void stringFieldPassesThroughUnchanged() {
        Map<String, Object> input = Map.of("stringField", "hello");
        NormalizeResult result = ENGINE.normalize(input, ctx);
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.payload().get("stringField")).isEqualTo("hello");
    }

    // ── undeclared field ──────────────────────────────────────────────────────

    @Test
    void undeclaredFieldPassesThroughWithoutError() {
        Map<String, Object> input = Map.of("unknownField", "whatever");
        NormalizeResult result = ENGINE.normalize(input, ctx);
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.payload().get("unknownField")).isEqualTo("whatever");
    }

    // ── null input value ──────────────────────────────────────────────────────

    @Test
    void nullValuePassesThroughOnAnyType() {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("numberField", null);
        NormalizeResult result = ENGINE.normalize(input, ctx);
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.payload().get("numberField")).isNull();
    }
}
