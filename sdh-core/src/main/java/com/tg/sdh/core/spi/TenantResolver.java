package com.tg.sdh.core.spi;

/**
 * SPI for resolving the current tenant ID from the security context.
 *
 * <p>The pipeline MUST call this SPI to obtain the tenant ID; it must never accept a tenant ID
 * supplied by the request body or mapping definition (D-11).
 */
public interface TenantResolver {

    /**
     * Returns the tenant ID for the currently authenticated principal.
     *
     * @return non-null tenant ID
     * @throws com.tg.sdh.core.SdhException if the tenant cannot be determined from the security
     *         context (unauthenticated request, misconfigured principal)
     */
    String resolve();
}
