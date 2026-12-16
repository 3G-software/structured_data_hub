package com.tg.sdh.core.spi;

import java.util.stream.Stream;

/**
 * SPI for pulling raw rows from an external source (file, API, database query, etc.).
 *
 * <p>Credentials must never be embedded in connector configuration; they are supplied at runtime
 * via {@code credential_ref} only (design §9).
 *
 * <p>Implementations must be stateless or thread-safe; the pipeline may call {@link #rows} from
 * multiple threads.
 */
public interface Connector {

    /**
     * Returns all rows from the source as a lazy stream. Callers are responsible for closing the
     * stream (use try-with-resources).
     *
     * @param context runtime parameters supplied by the import pipeline (source location, options)
     * @return a stream of {@link SourceRow}s ordered by their natural position in the source
     */
    Stream<SourceRow> rows(ConnectorContext context);

    /** Opaque bag of runtime parameters passed to {@link #rows}. */
    interface ConnectorContext {

        /**
         * Returns the value of the named parameter, or {@code null} if absent.
         *
         * @param name parameter name as configured in the connector definition
         * @return string value, or null
         */
        String param(String name);
    }
}
