package com.tg.sdh.hub.crm;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;

/**
 * CRM Customer domain record.
 *
 * <p>Canonical business entity stored in `crm.customer` table. Fields match the JSON schema
 * defined in `testdata/schemas/crm-customer-v1.json`.
 */
public final class Customer {

    private final String id;
    private final String tenantId;
    private final String sourceSystem;
    private final String externalId;
    private final String name;
    private final String phone;
    private final String customerType;
    private final String customerLevel;
    private final String salesName;
    private final Map<String, Object> attributes;
    private final String mappingId;
    private final String mappingVersion;
    private final int version;
    private final Instant createdAt;
    private final Instant updatedAt;

    @JsonCreator
    public Customer(
            @JsonProperty("id") String id,
            @JsonProperty("tenantId") String tenantId,
            @JsonProperty("sourceSystem") String sourceSystem,
            @JsonProperty("externalId") String externalId,
            @JsonProperty("name") String name,
            @JsonProperty("phone") String phone,
            @JsonProperty("customerType") String customerType,
            @JsonProperty("customerLevel") String customerLevel,
            @JsonProperty("salesName") String salesName,
            @JsonProperty("attributes") Map<String, Object> attributes,
            @JsonProperty("mappingId") String mappingId,
            @JsonProperty("mappingVersion") String mappingVersion,
            @JsonProperty("version") int version,
            @JsonProperty("createdAt") Instant createdAt,
            @JsonProperty("updatedAt") Instant updatedAt) {
        this.id = id;
        this.tenantId = Objects.requireNonNull(tenantId);
        this.sourceSystem = Objects.requireNonNull(sourceSystem);
        this.externalId = Objects.requireNonNull(externalId);
        this.name = name;
        this.phone = phone;
        this.customerType = customerType;
        this.customerLevel = customerLevel;
        this.salesName = salesName;
        this.attributes = attributes != null ? Map.copyOf(attributes) : Map.of();
        this.mappingId = mappingId;
        this.mappingVersion = mappingVersion;
        this.version = version;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public String id() {
        return id;
    }

    public String tenantId() {
        return tenantId;
    }

    public String sourceSystem() {
        return sourceSystem;
    }

    public String externalId() {
        return externalId;
    }

    public String name() {
        return name;
    }

    public String phone() {
        return phone;
    }

    public String customerType() {
        return customerType;
    }

    public String customerLevel() {
        return customerLevel;
    }

    public String salesName() {
        return salesName;
    }

    public Map<String, Object> attributes() {
        return attributes;
    }

    public String mappingId() {
        return mappingId;
    }

    public String mappingVersion() {
        return mappingVersion;
    }

    public int version() {
        return version;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }
}
