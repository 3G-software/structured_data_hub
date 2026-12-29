package com.tg.sdh.mapping;

import com.tg.sdh.core.SdhErrorCode;
import com.tg.sdh.core.SdhException;
import com.tg.sdh.core.spi.TransformFunction;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Registry of allowlisted {@link TransformFunction} implementations (design §5.4). Functions are
 * keyed by their upper-case name (e.g. {@code "TRIM"}). No scripting is ever accepted.
 *
 * <p>Use {@link #builder()} to construct an instance pre-loaded with the built-in functions, or
 * start with an empty registry and register functions individually.
 */
public final class TransformFunctionRegistry {

    private final Map<String, TransformFunction> functions;

    private TransformFunctionRegistry(Map<String, TransformFunction> functions) {
        this.functions = Collections.unmodifiableMap(new LinkedHashMap<>(functions));
    }

    /** Returns a new, empty registry. */
    public static TransformFunctionRegistry empty() {
        return new TransformFunctionRegistry(Map.of());
    }

    /** Returns a builder pre-loaded with zero functions. */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Returns the function registered under {@code name} (case-insensitive).
     *
     * @throws SdhException with {@link SdhErrorCode#TRANSFORM_UNKNOWN} when {@code name} is not
     *                      registered
     */
    public TransformFunction get(String name) {
        Objects.requireNonNull(name, "name");
        TransformFunction fn = functions.get(name.toUpperCase());
        if (fn == null) {
            throw new SdhException(SdhErrorCode.TRANSFORM_UNKNOWN, "Transform function not registered: '" + name + "'");
        }
        return fn;
    }

    /**
     * Returns {@code true} when a function named {@code name} is registered (case-insensitive).
     */
    public boolean contains(String name) {
        return name != null && functions.containsKey(name.toUpperCase());
    }

    /**
     * Validates {@code params} against the named function's declared contract.
     *
     * @throws SdhException with {@link SdhErrorCode#TRANSFORM_UNKNOWN} when unknown
     * @throws SdhException with {@link SdhErrorCode#TRANSFORM_PARAM_INVALID} when params are
     *                      invalid
     */
    public void validateParams(String name, Map<String, Object> params) {
        TransformFunction fn = get(name);
        Map<String, Object> safe = params != null ? params : Map.of();
        fn.validateParams(safe);
    }

    /** All registered function names (upper-case), in registration order. */
    public Set<String> names() {
        return functions.keySet();
    }

    // ── builder ───────────────────────────────────────────────────────────────

    public static final class Builder {

        private final LinkedHashMap<String, TransformFunction> map = new LinkedHashMap<>();

        private Builder() {}

        /**
         * Registers a function under {@code name} (stored and looked up in upper-case).
         *
         * @throws IllegalArgumentException when {@code name} is blank
         * @throws IllegalStateException when {@code name} is already registered
         */
        public Builder register(String name, TransformFunction fn) {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(fn, "fn");
            if (name.isBlank()) {
                throw new IllegalArgumentException("function name must not be blank");
            }
            String key = name.toUpperCase();
            if (map.containsKey(key)) {
                throw new IllegalStateException("Transform function already registered: " + key);
            }
            map.put(key, fn);
            return this;
        }

        public TransformFunctionRegistry build() {
            return new TransformFunctionRegistry(map);
        }
    }
}
