package com.tg.sdh.mapping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tg.sdh.core.SdhErrorCode;
import com.tg.sdh.core.SdhException;
import com.tg.sdh.core.spi.TransformFunction;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Table-driven unit tests for each built-in transform function: normal, null, empty and
 * invalid inputs.
 */
class BuiltInTransformFunctionsTest {

    private static final TransformFunctionRegistry REGISTRY = BuiltInTransformFunctions.registry();

    private static TransformFunction fn(String name) {
        return REGISTRY.get(name);
    }

    // ── TRIM ──────────────────────────────────────────────────────────────────

    @Test
    void trimStripsLeadingAndTrailingSpaces() {
        assertThat(fn("TRIM").apply("  hello  ", Map.of())).isEqualTo("hello");
    }

    @Test
    void trimPassesThroughNull() {
        assertThat(fn("TRIM").apply(null, Map.of())).isNull();
    }

    @Test
    void trimPassesThroughNonString() {
        Object num = 42;
        assertThat(fn("TRIM").apply(num, Map.of())).isEqualTo(42);
    }

    @Test
    void trimEmptyStringReturnsEmptyString() {
        assertThat(fn("TRIM").apply("", Map.of())).isEqualTo("");
    }

    // ── EMPTY_TO_NULL ─────────────────────────────────────────────────────────

    @Test
    void emptyToNullConvertsEmptyString() {
        assertThat(fn("EMPTY_TO_NULL").apply("", Map.of())).isNull();
    }

    @Test
    void emptyToNullConvertsBlankString() {
        assertThat(fn("EMPTY_TO_NULL").apply("   ", Map.of())).isNull();
    }

    @Test
    void emptyToNullPassesThroughNonEmpty() {
        assertThat(fn("EMPTY_TO_NULL").apply("hello", Map.of())).isEqualTo("hello");
    }

    @Test
    void emptyToNullPassesThroughNull() {
        assertThat(fn("EMPTY_TO_NULL").apply(null, Map.of())).isNull();
    }

    // ── PHONE_NORMALIZE ───────────────────────────────────────────────────────

    @Test
    void phoneNormalizeCleanElevenDigits() {
        assertThat(fn("PHONE_NORMALIZE").apply("13800000001", Map.of())).isEqualTo("13800000001");
    }

    @Test
    void phoneNormalizeStripsSpacesAndDashes() {
        assertThat(fn("PHONE_NORMALIZE").apply("138-0000-0001", Map.of())).isEqualTo("13800000001");
    }

    @Test
    void phoneNormalizePlus86Prefix13Digits() {
        assertThat(fn("PHONE_NORMALIZE").apply("+8613800000001", Map.of())).isEqualTo("13800000001");
    }

    @Test
    void phoneNormalizePassesThroughNull() {
        assertThat(fn("PHONE_NORMALIZE").apply(null, Map.of())).isNull();
    }

    @Test
    void phoneNormalizeThrowsOnNonDigits() {
        assertThatThrownBy(() -> fn("PHONE_NORMALIZE").apply("abc-phone", Map.of()))
                .isInstanceOf(SdhException.class)
                .satisfies(
                        ex -> assertThat(((SdhException) ex).getErrorCode()).isEqualTo(SdhErrorCode.TRANSFORM_FAILED));
    }

    // ── DATE_FORMAT ───────────────────────────────────────────────────────────

    @Test
    void dateFormatConvertsValidDate() {
        Map<String, Object> params = Map.of("inputPatterns", List.of("yyyy-MM-dd"), "outputPattern", "dd/MM/yyyy");
        assertThat(fn("DATE_FORMAT").apply("2024-03-15", params)).isEqualTo("15/03/2024");
    }

    @Test
    void dateFormatTriesMultiplePatterns() {
        Map<String, Object> params =
                Map.of("inputPatterns", List.of("MM/dd/yyyy", "yyyy-MM-dd"), "outputPattern", "yyyy-MM-dd");
        assertThat(fn("DATE_FORMAT").apply("03/15/2024", params)).isEqualTo("2024-03-15");
    }

    @Test
    void dateFormatPassesThroughNull() {
        Map<String, Object> params = Map.of("inputPatterns", List.of("yyyy-MM-dd"), "outputPattern", "dd/MM/yyyy");
        assertThat(fn("DATE_FORMAT").apply(null, params)).isNull();
    }

    @Test
    void dateFormatThrowsOnUnparseable() {
        Map<String, Object> params = Map.of("inputPatterns", List.of("yyyy-MM-dd"), "outputPattern", "dd/MM/yyyy");
        assertThatThrownBy(() -> fn("DATE_FORMAT").apply("not-a-date", params))
                .isInstanceOf(SdhException.class)
                .satisfies(
                        ex -> assertThat(((SdhException) ex).getErrorCode()).isEqualTo(SdhErrorCode.TRANSFORM_FAILED));
    }

    // ── DECIMAL_NORMALIZE ─────────────────────────────────────────────────────

    @Test
    void decimalNormalizeStripsCommas() {
        assertThat(fn("DECIMAL_NORMALIZE").apply("1,234,567.89", Map.of())).isEqualTo("1234567.89");
    }

    @Test
    void decimalNormalizePlainNumber() {
        assertThat(fn("DECIMAL_NORMALIZE").apply("42.5", Map.of())).isEqualTo("42.5");
    }

    @Test
    void decimalNormalizePassesThroughNull() {
        assertThat(fn("DECIMAL_NORMALIZE").apply(null, Map.of())).isNull();
    }

    @Test
    void decimalNormalizeThrowsOnNonNumeric() {
        assertThatThrownBy(() -> fn("DECIMAL_NORMALIZE").apply("not-a-number", Map.of()))
                .isInstanceOf(SdhException.class)
                .satisfies(
                        ex -> assertThat(((SdhException) ex).getErrorCode()).isEqualTo(SdhErrorCode.TRANSFORM_FAILED));
    }

    // ── ENUM_MAPPING ──────────────────────────────────────────────────────────

    @Test
    void enumMappingMapsKnownValue() {
        Map<String, Object> params =
                Map.of("mapping", Map.of("ENTERPRISE", "企业", "PERSONAL", "个人"), "onUnmapped", "FAIL");
        assertThat(fn("ENUM_MAPPING").apply("ENTERPRISE", params)).isEqualTo("企业");
    }

    @Test
    void enumMappingPassesThroughNull() {
        Map<String, Object> params = Map.of("mapping", Map.of(), "onUnmapped", "FAIL");
        assertThat(fn("ENUM_MAPPING").apply(null, params)).isNull();
    }

    @Test
    void enumMappingOnUnmappedFail() {
        Map<String, Object> params = Map.of("mapping", Map.of("A", "B"), "onUnmapped", "FAIL");
        assertThatThrownBy(() -> fn("ENUM_MAPPING").apply("UNKNOWN", params))
                .isInstanceOf(SdhException.class)
                .satisfies(
                        ex -> assertThat(((SdhException) ex).getErrorCode()).isEqualTo(SdhErrorCode.TRANSFORM_FAILED));
    }

    @Test
    void enumMappingOnUnmappedNull() {
        Map<String, Object> params = Map.of("mapping", Map.of("A", "B"), "onUnmapped", "NULL");
        assertThat(fn("ENUM_MAPPING").apply("UNKNOWN", params)).isNull();
    }

    @Test
    void enumMappingOnUnmappedPassthrough() {
        Map<String, Object> params = Map.of("mapping", Map.of("A", "B"), "onUnmapped", "PASSTHROUGH");
        assertThat(fn("ENUM_MAPPING").apply("UNKNOWN", params)).isEqualTo("UNKNOWN");
    }

    // ── LOWERCASE ─────────────────────────────────────────────────────────────

    @Test
    void lowercaseConvertsString() {
        assertThat(fn("LOWERCASE").apply("HELLO World", Map.of())).isEqualTo("hello world");
    }

    @Test
    void lowercasePassesThroughNull() {
        assertThat(fn("LOWERCASE").apply(null, Map.of())).isNull();
    }

    // ── UPPERCASE ─────────────────────────────────────────────────────────────

    @Test
    void uppercaseConvertsString() {
        assertThat(fn("UPPERCASE").apply("hello world", Map.of())).isEqualTo("HELLO WORLD");
    }

    @Test
    void uppercasePassesThroughNull() {
        assertThat(fn("UPPERCASE").apply(null, Map.of())).isNull();
    }

    // ── DEFAULT_VALUE ─────────────────────────────────────────────────────────

    @Test
    void defaultValueSubstitutesOnNull() {
        assertThat(fn("DEFAULT_VALUE").apply(null, Map.of("value", "DEFAULT"))).isEqualTo("DEFAULT");
    }

    @Test
    void defaultValuePassesThroughNonNull() {
        assertThat(fn("DEFAULT_VALUE").apply("existing", Map.of("value", "DEFAULT")))
                .isEqualTo("existing");
    }

    @Test
    void defaultValueThrowsOnMissingParam() {
        assertThatThrownBy(() -> fn("DEFAULT_VALUE").apply(null, Map.of()))
                .isInstanceOf(SdhException.class)
                .satisfies(ex ->
                        assertThat(((SdhException) ex).getErrorCode()).isEqualTo(SdhErrorCode.TRANSFORM_PARAM_INVALID));
    }

    @Test
    void defaultValueEmptyStringIsNotNull() {
        assertThat(fn("DEFAULT_VALUE").apply("", Map.of("value", "X"))).isEqualTo("");
    }
}
