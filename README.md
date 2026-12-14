# Structured Data Hub (SDH)

Structured Data Hub is an open-source Java infrastructure project for bringing structured business data from many different source systems into **one standard, validated, traceable domain model**. It is built for AI applications and enterprise systems.

> **Status: pre-alpha.** The design is complete and implementation is starting. Nothing is runnable yet. Progress is tracked in [PROJECT_PLAN.md](PROJECT_PLAN.md).

## The problem

Different systems describe the same business object in different ways. Here is a customer as two CRMs export it:

| CRM A | CRM B | Meaning |
|---|---|---|
| `customer_name` | `company` | Customer name |
| `mobile` | `phone_number` | Phone |
| `customer_type` = `ENTERPRISE` | `business_type` = `CORPORATE` | Customer type |
| `customer_level` = `A` | `grade` = `VIP` | Customer level |
| `sales_name` | `account_manager` | Account owner |

When every application writes its own conversion code for this, you get duplicated cleaning logic, inconsistent standards, and data you can't trace back to its source. SDH does this work once, driven by configuration.

## What SDH does

- **Schema registry.** Define domain models with JSON Schema (Draft 2020-12) plus `x-sdh-*` extensions, such as sensitive or searchable fields. Published versions can't be changed.
- **Configuration-driven mapping.** One Mapping Definition (JSON) per source maps source columns to the standard schema. There is no per-source Java code.
- **Allowlisted transforms.** `TRIM`, `PHONE_NORMALIZE`, `DATE_FORMAT`, `ENUM_MAPPING` and others. Scripts embedded in mappings are never run.
- **Validation.** JSON Schema validation plus domain rules per Hub. Every error records the original row number, field path and error code.
- **Import pipeline.** Excel and CSV connectors, raw-data retention, import batches with clear statuses, idempotent writes (UPSERT or IGNORE) and retry of failed records.
- **Lineage.** Each record keeps its source system, external ID, import batch, raw record and the Mapping version that produced it.
- **Two ways to use it.** Embed it as a Java library through a Spring Boot starter, or run it as a REST service. Both use the same service layer.

## How it works

```text
Excel / CSV
   -> Connector -> raw_record
   -> Mapping (per-source Mapping Definition)
   -> Normalization (types)
   -> Validation (JSON Schema + domain rules)
   -> RecordWriter (per Hub) -> Hub table, e.g. crm.customer
   -> import_batch summary and validation_error report
```

The architecture is **Core + independent Hubs**:

- **SDH Core** provides the shared building blocks: schemas, mapping, validation, import, storage SPI and governance.
- **Hubs** (CRM first, then ERP, HR and others) each own their domain model and tables. Core never depends on a Hub, and Hubs never depend on each other.
- **Applications** combine data from several Hubs themselves. SDH does not do cross-Hub joins.

The first release ships as a modular monolith on PostgreSQL. Hub tables have typed core columns plus a JSONB `attributes` column for extensions.

## The MVP proof

> Two CRM Excel files with completely different columns, run through two different Mapping Definitions, produce **identical standard Customer business data**.

This is checked by automated end-to-end tests against real PostgreSQL (Testcontainers). The test data lives in [`testdata/`](testdata/).

## Technology

| Area | Choice |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 4.2 (Spring Framework 7.1, Jackson 3). Full pinned toolchain in [PROJECT_PLAN.md](PROJECT_PLAN.md), task M0-01 |
| Database | PostgreSQL 18 with JSONB |
| Schema standard | JSON Schema Draft 2020-12 + SDH extensions |
| File parsing | Apache POI (Excel), Apache Commons CSV |
| Build | Maven multi-module |
| Testing | JUnit 5, AssertJ, Testcontainers, ArchUnit |

Maven coordinates: groupId `com.tg.sdh`, base package `com.tg.sdh`.

## Project layout (planned)

```text
sdh-core/                 domain objects, errors, SPIs
sdh-schema/               schema registry and JSON Schema validation
sdh-mapping/              mapping engine, transforms, normalization
sdh-validation/           schema and domain validation
sdh-import/               import pipeline, batches, retry
sdh-storage-postgresql/   PostgreSQL repositories and migrations
sdh-connector-file/       Excel and CSV connectors
sdh-spring-boot-starter/  auto-configuration (the Java SDK)
sdh-rest-server/          REST API and runnable application
hubs/sdh-hub-crm/         CRM Hub: Customer model and writer
sdh-test-support/         fixtures and test helpers
sdh-integration-tests/    integration and end-to-end tests
testdata/                 standard schemas, mappings, source files, expected results
```

## Getting started

Not available yet. Once milestone M0 is done, the intended workflow is:

```bash
# Start PostgreSQL
docker compose up -d

# Build and run all tests (Docker is required for Testcontainers)
mvn clean verify

# Unit tests only / integration tests / end-to-end tests
mvn test
mvn verify -Pintegration-test
mvn verify -Pe2e-test
```

Requirements: JDK 21, Maven 3.9+, Docker.

## Not in scope for the first release

A general data warehouse, cross-Hub joins, ETL scheduling, BI and reporting, lineage visualisation, user-supplied scripts, custom document parsers, and a full identity and permission system.

## Documentation

- [PROJECT_DESIGN.md](PROJECT_DESIGN.md): full design (in Chinese)
- [PROJECT_PLAN.md](PROJECT_PLAN.md): implementation plan, decisions and task list

## License

To be decided.
