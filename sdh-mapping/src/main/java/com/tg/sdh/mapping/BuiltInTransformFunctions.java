package com.tg.sdh.mapping;

import com.tg.sdh.mapping.transforms.DateFormatFunction;
import com.tg.sdh.mapping.transforms.DecimalNormalizeFunction;
import com.tg.sdh.mapping.transforms.DefaultValueFunction;
import com.tg.sdh.mapping.transforms.EmptyToNullFunction;
import com.tg.sdh.mapping.transforms.EnumMappingFunction;
import com.tg.sdh.mapping.transforms.LowercaseFunction;
import com.tg.sdh.mapping.transforms.PhoneNormalizeFunction;
import com.tg.sdh.mapping.transforms.TrimFunction;
import com.tg.sdh.mapping.transforms.UppercaseFunction;

/**
 * Factory that creates a {@link TransformFunctionRegistry} pre-loaded with every built-in
 * transform function (design §5.4). Call {@link #registry()} to get a ready-to-use instance.
 */
public final class BuiltInTransformFunctions {

    private BuiltInTransformFunctions() {}

    /** Returns a new registry containing all nine built-in transform functions. */
    public static TransformFunctionRegistry registry() {
        return TransformFunctionRegistry.builder()
                .register("TRIM", new TrimFunction())
                .register("EMPTY_TO_NULL", new EmptyToNullFunction())
                .register("PHONE_NORMALIZE", new PhoneNormalizeFunction())
                .register("DATE_FORMAT", new DateFormatFunction())
                .register("DECIMAL_NORMALIZE", new DecimalNormalizeFunction())
                .register("ENUM_MAPPING", new EnumMappingFunction())
                .register("LOWERCASE", new LowercaseFunction())
                .register("UPPERCASE", new UppercaseFunction())
                .register("DEFAULT_VALUE", new DefaultValueFunction())
                .build();
    }
}
