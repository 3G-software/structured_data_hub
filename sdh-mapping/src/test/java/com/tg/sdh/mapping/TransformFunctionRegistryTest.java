package com.tg.sdh.mapping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tg.sdh.core.SdhErrorCode;
import com.tg.sdh.core.SdhException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TransformFunctionRegistryTest {

    @Test
    void unknownFunctionNameThrowsTransformUnknown() {
        TransformFunctionRegistry registry = TransformFunctionRegistry.empty();

        assertThatThrownBy(() -> registry.get("DOES_NOT_EXIST"))
                .isInstanceOf(SdhException.class)
                .satisfies(
                        ex -> assertThat(((SdhException) ex).getErrorCode()).isEqualTo(SdhErrorCode.TRANSFORM_UNKNOWN));
    }

    @Test
    void functionNamesAreCaseInsensitive() {
        TransformFunctionRegistry registry = TransformFunctionRegistry.builder()
                .register("TRIM", (v, p) -> v)
                .build();

        assertThat(registry.contains("trim")).isTrue();
        assertThat(registry.contains("TRIM")).isTrue();
        assertThat(registry.contains("Trim")).isTrue();
        assertThat(registry.get("trim")).isNotNull();
    }

    @Test
    void duplicateRegistrationThrows() {
        assertThatThrownBy(() -> TransformFunctionRegistry.builder()
                        .register("TRIM", (v, p) -> v)
                        .register("TRIM", (v, p) -> v)
                        .build())
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void containsReturnsFalseForUnknown() {
        TransformFunctionRegistry registry = TransformFunctionRegistry.empty();
        assertThat(registry.contains("TRIM")).isFalse();
    }

    @Test
    void validateParamsWithDateFormatMissingInputPatternsThrowsParamInvalid() {
        TransformFunctionRegistry registry = BuiltInTransformFunctions.registry();

        // DATE_FORMAT needs 'inputPatterns' and 'outputPattern'
        assertThatThrownBy(() -> registry.validateParams("DATE_FORMAT", Map.of("outputPattern", "yyyy-MM-dd")))
                .isInstanceOf(SdhException.class)
                .satisfies(ex ->
                        assertThat(((SdhException) ex).getErrorCode()).isEqualTo(SdhErrorCode.TRANSFORM_PARAM_INVALID));
    }

    @Test
    void validateParamsWithDateFormatMissingOutputPatternThrowsParamInvalid() {
        TransformFunctionRegistry registry = BuiltInTransformFunctions.registry();

        assertThatThrownBy(() -> registry.validateParams("DATE_FORMAT", Map.of("inputPatterns", List.of("yyyy-MM-dd"))))
                .isInstanceOf(SdhException.class)
                .satisfies(ex ->
                        assertThat(((SdhException) ex).getErrorCode()).isEqualTo(SdhErrorCode.TRANSFORM_PARAM_INVALID));
    }

    @Test
    void validateParamsWithEnumMappingMissingMappingThrowsParamInvalid() {
        TransformFunctionRegistry registry = BuiltInTransformFunctions.registry();

        assertThatThrownBy(() -> registry.validateParams("ENUM_MAPPING", Map.of("onUnmapped", "FAIL")))
                .isInstanceOf(SdhException.class)
                .satisfies(ex ->
                        assertThat(((SdhException) ex).getErrorCode()).isEqualTo(SdhErrorCode.TRANSFORM_PARAM_INVALID));
    }

    @Test
    void validateParamsWithEnumMappingInvalidOnUnmappedThrowsParamInvalid() {
        TransformFunctionRegistry registry = BuiltInTransformFunctions.registry();

        assertThatThrownBy(() ->
                        registry.validateParams("ENUM_MAPPING", Map.of("mapping", Map.of(), "onUnmapped", "KABOOM")))
                .isInstanceOf(SdhException.class)
                .satisfies(ex ->
                        assertThat(((SdhException) ex).getErrorCode()).isEqualTo(SdhErrorCode.TRANSFORM_PARAM_INVALID));
    }

    @Test
    void validateParamsNullMapTreatedAsEmpty() {
        TransformFunctionRegistry registry = BuiltInTransformFunctions.registry();
        // TRIM has no required params: null map must not throw
        registry.validateParams("TRIM", null);
    }

    @Test
    void builtInRegistryContainsAllNineFunctions() {
        TransformFunctionRegistry registry = BuiltInTransformFunctions.registry();

        assertThat(registry.names())
                .containsExactlyInAnyOrder(
                        "TRIM",
                        "EMPTY_TO_NULL",
                        "PHONE_NORMALIZE",
                        "DATE_FORMAT",
                        "DECIMAL_NORMALIZE",
                        "ENUM_MAPPING",
                        "LOWERCASE",
                        "UPPERCASE",
                        "DEFAULT_VALUE");
    }
}
