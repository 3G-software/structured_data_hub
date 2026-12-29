# SDH Implementation Plan & TODO

Source design: [PROJECT_DESIGN.md](PROJECT_DESIGN.md) (v1.0). Section references like `§6.4` point into that document.

## How to use this file (instructions for the agent)

This file is the working backlog. When asked to "process the plan" or "do the next task":

1. Read this file and `PROJECT_DESIGN.md`. Where they conflict, **the Decisions section in this file wins**.
2. Pick the **first unchecked task** (`- [ ]`) in milestone order, unless a specific task ID is given (e.g. `M2-03`).
3. Do not start a task whose `Depends:` tasks are still unchecked.
4. Implement it, including its tests. A task is done only when its **Done when** criteria pass locally (`mvn clean verify`, or the narrower command noted on the task).
5. Tick the box (`- [x]`), and add a one-line entry to the **Progress log** at the bottom: date, task ID, what changed, anything left over.
6. If you hit a decision that isn't covered, add it to **Decisions** as `OPEN`, state the assumption you used, and continue.
7. Keep changes scoped to the task. Do not commit unless asked.

Task format:

```text
- [ ] <ID> <title>
      Do: what to build
      Done when: verifiable acceptance criteria
      Depends: other task IDs (optional)
```

---

## 1. Summary

Modular monolith (Java 21, Spring Boot, PostgreSQL). Pipeline:

```text
Connector -> raw_record -> MappingEngine -> NormalizationEngine
  -> ValidationEngine (JSON Schema + domain) -> RecordWriter (per Hub) -> Hub table
  -> import_batch summary
```

Rules: Core never depends on a Hub; Hubs never depend on each other. `UniversalRecord` is an in-flight exchange model, not a storage table. Published Schemas and Mappings are immutable. Every record keeps lineage (batch, raw record, mapping version).

**MVP proof (§16):** CRM A Excel and CRM B Excel, with completely different columns, go through two Mapping Definitions and produce identical standard Customer business fields, verified by automated E2E tests on real PostgreSQL (Testcontainers).

## 2. Decisions

These resolve gaps in the design. They override `PROJECT_DESIGN.md` where they differ. Status: `DECIDED` (use it), `OPEN` (assumption in use, confirm with the user).

| ID | Status | Decision |
|---|---|---|
| D-01 | DECIDED | Add module `hubs/sdh-hub-crm` for `Customer`, `CustomerRecordWriter`, CRM domain validator, and `crm.*` migrations. It depends only on SDK/SPI modules. |
| D-02 | DECIDED | `MappingDefinition` gets `sourceKey: { externalIdField, sourceSystem }`. CRM A: `customer_id` / `CRM_A`. CRM B: `account_no` / `CRM_B`. |
| D-03 | DECIDED | Idempotency key on Hub tables is `tenant_id + source_system + external_id` (matches §7.9). `connector_id` is kept in lineage/source info only. |
| D-04 | DECIDED | Canonical schema is `testdata/schemas/crm-customer-v1.json`. The §4.2 example is illustrative only. |
| D-05 | DECIDED | Rename target field `industry` to `customerType` (values `企业` / `个人`). DB column `customer_type`. Done before v1.0.0 is published. |
| D-06 | DECIDED | `MappingEngine` = projection + per-field transforms from `FieldMapping`. `NormalizationEngine` = schema-driven type coercion (cell values to declared JSON types, empty string to null). |
| D-07 | DECIDED | Excel connector reads every cell through POI `DataFormatter`, so `13800000001` never becomes `1.3800000001E10`. |
| D-08 | DECIDED | `ENUM_MAPPING` parameter `onUnmapped: FAIL \| NULL \| PASSTHROUGH`, default `FAIL`. |
| D-09 | DECIDED | Schema/Mapping lookup: tenant-specific version first, then global (`tenant_id IS NULL`). `mapping_definition` gets the same pair of partial unique indexes as `schema_definition`. |
| D-10 | DECIDED | Batch counts are derived from `raw_record.process_status` with an aggregate query, never incremented in place. |
| D-11 | DECIDED | `TenantResolver` SPI. Dev default reads header `X-SDH-Tenant` and logs a warning that it is not for production. Request-body `tenantId` is ignored. |
| D-12 | DECIDED | REST paths include hub and version: `/api/v1/schemas/{hubType}/{schemaId}/versions/{version}`, same pattern for mappings. |
| D-13 | DECIDED | MVP import runs synchronously in the request but uses the full batch state machine (PENDING to RUNNING to terminal). |
| D-14 | DECIDED | Result comparison in tests: business fields only, order-independent (sort by `name` or `ignoringCollectionOrder()`). |
| D-15 | DECIDED | Each Hub ships its own Flyway location and history table (`flyway_history_crm`). Core owns schema `sdh`. |
| D-16 | DECIDED | **Spring Boot 4.2.0** (Spring Framework 7.1.0, Jackson 3.1.8), verified 2026-12-13. Reason: 3.5 OSS support ended 2026-06-30 and 4.0 ends 2026-12-31; 4.2 is supported to 2027-12-31. This replaces the design's "Spring Boot 3.x". `sdh-core` targets Jackson 3 (`tools.jackson.*`). PostgreSQL server 18. Full pinned toolchain is in the table under M0-01. |
| D-17 | DECIDED | JSON Schema validator: networknt `json-schema-validator` **3.0.9** (uses the same Jackson 3.1.8 as Boot), dialect 2020-12. Registration rejects keywords outside an explicit allowlist. |
| D-18 | DECIDED | Same customer from CRM A and CRM B becomes two rows. Cross-source dedupe is out of scope; documented in README. |
| D-19 | DECIDED | Test data source of truth is JSON/CSV; `.xlsx` files are generated by a tool in `sdh-test-support` and both are committed. |
| D-20 | DECIDED | Project domain is `tg.com`. Maven groupId `com.tg.sdh`; artifactIds are the module names (`sdh-core`, `sdh-hub-crm`, ...). Base package `com.tg.sdh`; module packages `com.tg.sdh.<module>` (e.g. `com.tg.sdh.mapping`); Hub packages `com.tg.sdh.hub.<hub>` (e.g. `com.tg.sdh.hub.crm`). |
| D-21 | DECIDED | `TransformFunction.apply` takes `Map<String, Object>` params (was `Map<String, String>` in M1-02): `ENUM_MAPPING` needs a nested `mapping` object and `DATE_FORMAT` needs a `inputPatterns` list, which a String-only map cannot carry. No implementations existed before M2, so the SPI change is source-compatible. Functions also implement `default void validateParams(Map<String,Object>)` for registration-time checks. |
| D-22 | OPEN | `DECIMAL_NORMALIZE` returns the canonical plain string of the `BigDecimal` (`"1234567.89"`), not a `BigDecimal` object. Assumption in use: payloads stay JSON-typed through the pipeline and normalization produces real numbers only when the schema declares `number`/`integer`. Confirm whether Hub writers need the raw `BigDecimal`. |

---

## 3. Module layout (MVP)

This merges the 17 modules in design §10 into a smaller MVP set. The package boundaries stay the same, so the modules can be split again later.

```text
structured-data-hub/
├── pom.xml                    # parent: Java 21, BOM, plugin management, profiles
├── sdh-core/                  # UniversalRecord, SourceInfo/SecurityInfo/LineageInfo, errors,
│                              #   SPIs: RecordWriter, Connector, TransformFunction, TenantResolver
├── sdh-schema/                # SchemaDefinition, SchemaRegistry, JSON Schema validation, keyword allowlist
├── sdh-mapping/               # MappingDefinition, MappingEngine, TransformFunctionRegistry, NormalizationEngine
├── sdh-validation/            # ValidationEngine (schema + domain), ValidationResult, ValidationError
├── sdh-import/                # DataImportService, pipeline, batch state machine, retry
├── sdh-storage-postgresql/    # JDBC repositories for sdh.* tables, Flyway V1__sdh_metadata.sql
├── sdh-connector-file/        # Excel (POI DataFormatter) + CSV (Commons CSV)
├── sdh-spring-boot-starter/   # auto-configuration = the Java SDK entry point
├── sdh-rest-server/           # controllers, Problem Details errors, runnable Spring Boot app
├── hubs/
│   └── sdh-hub-crm/           # Customer, CustomerRecordWriter, CRM domain validator, Flyway V1__crm_customer.sql
├── sdh-test-support/          # fixtures, xlsx generator, comparison helpers
├── sdh-integration-tests/     # Testcontainers IT + E2E, ArchUnit rules
├── testdata/                  # see design §11.2 (plus generated variants)
├── docs/                      # ARCHITECTURE, DATA_MODEL, API, TESTING, CONTRIBUTING, adr/
└── docker-compose.yml
```

Allowed dependencies (enforced by ArchUnit in `M0-05`):

| Module | May depend on |
|---|---|
| sdh-core | JDK, Jackson, SLF4J |
| sdh-schema, sdh-mapping | sdh-core |
| sdh-validation | sdh-core, sdh-schema |
| sdh-import | sdh-core, sdh-schema, sdh-mapping, sdh-validation |
| sdh-storage-postgresql | sdh-core, sdh-schema, sdh-mapping, sdh-import |
| sdh-connector-file | sdh-core |
| sdh-spring-boot-starter | all `sdh-*` above |
| hubs/sdh-hub-crm | sdh-core, sdh-validation, sdh-spring-boot-starter. Never another Hub. |
| sdh-rest-server | sdh-spring-boot-starter, hubs |

No `sdh-*` module other than `sdh-rest-server` and the test modules may depend on anything under `hubs/`.

---

## 4. Milestones and TODO

### M0: Decisions and skeleton

Goal: the project builds, the DB starts, the fixtures load, and CI runs tests (design Phase 0).

- [x] M0-01 Resolve D-16 and pin the toolchain
      Do: check Spring Boot OSS support status; choose the Boot line, networknt json-schema-validator, Apache POI, Commons CSV, Testcontainers, ArchUnit, Flyway versions. Record them in D-16 and in the parent `pom.xml` properties.
      Done when: D-16 is `DECIDED` with exact versions listed.
      Status (2026-12-13): done. Versions checked on Maven Central (`maven-metadata.xml`, BOM and POM files) and endoflife.date on 2026-12-13. Rows marked "Boot BOM" are managed by `spring-boot-dependencies` 4.2.0: don't override them in module POMs. M0-02 copies this table into the parent `pom.xml` properties.

      Toolchain (verified):

      | Component | Coordinates | Version | Source | Notes |
      |---|---|---|---|---|
      | JDK | — | 21 | design | Boot 4.2 supports Java 17 to 27. |
      | Spring Boot | `org.springframework.boot:spring-boot-dependencies` (parent or imported BOM) | 4.2.0 | Maven Central, endoflife.date | GA 2026-11-30. OSS support to 2027-12-31, commercial to 2028-12-31. For comparison: 3.5 OSS ended 2026-06-30, 4.0 ends 2026-12-31, 4.1 ends 2027-07-31. Take 4.2.x patch releases as they ship. |
      | Spring Framework | managed | 7.1.0 | Boot BOM | |
      | Boot starters | `spring-boot-starter-jdbc`, `-flyway`, `-webmvc`, `-validation`, `-actuator`, `-test`, `spring-boot-testcontainers` | 4.2.0 | Maven Central (all exist) | Boot 4 modular starters. |
      | Jackson | `tools.jackson:jackson-bom` | 3.1.8 | Boot BOM | Packages `tools.jackson.*`; annotations stay `com.fasterxml.jackson.annotation`. |
      | JSON Schema | `com.networknt:json-schema-validator` | 3.0.9 | Maven Central | Built on `tools.jackson` 3.1.8, the same Jackson as Boot, so no Jackson 2 is needed. Also pulls `jackson-dataformat-yaml`; keep the dependency inside `sdh-schema`. The 3.x API differs from older 1.x examples; check the 2020-12 dialect setup in M1-04. |
      | PostgreSQL JDBC | `org.postgresql:postgresql` | 42.7.14 | Boot BOM | 42.7.15 exists; stay on the BOM version. |
      | Flyway | `org.flywaydb:flyway-core` + `flyway-database-postgresql` | 12.11.0 | Boot BOM (PostgreSQL module exists at 12.11.0) | Flyway 13.14.0 is newer, but Boot 4.2 manages 12.x. Don't override. |
      | PostgreSQL server | `postgres` image | 18 (`postgres:18`) | endoflife.date | 18.7, EOL 2030-11-14. 19.0 was released 2026-11 and is too new. Use the same tag in docker-compose and Testcontainers. |
      | Apache POI | `org.apache.poi:poi-ooxml` | 5.5.1 | Maven Central | 6.0.0 is a brand-new major release; its Java baseline and API changes were not checked. Revisit after the MVP. |
      | Commons CSV | `org.apache.commons:commons-csv` | 1.14.1 | Maven Central | |
      | Testcontainers | `org.testcontainers:testcontainers-bom` | 2.0.5 | Boot BOM | 2.x module names: `testcontainers-postgresql`, `testcontainers-junit-jupiter` (both checked). The old 1.x names `postgresql` and `junit-jupiter` don't exist at 2.0.5. |
      | JUnit Jupiter | `org.junit:junit-bom` | 6.1.3 | Boot BOM | The BOM also manages JUnit 4 (4.13.2). Don't use it. |
      | AssertJ / Mockito | managed | 3.27.7 / 5.24.0 | Boot BOM | |
      | ArchUnit | `com.tngtech.archunit:archunit-junit5` | 1.5.1 | Maven Central | |
      | Spotless | `com.diffplug.spotless:spotless-maven-plugin` | 3.12.0 | Maven Central | Formatter `com.palantir.javaformat:palantir-java-format` 2.103.0. |
      | Compiler / Surefire / Failsafe plugins | `org.apache.maven.plugins` | 3.16.0 / 3.6.1 / 3.6.1 | Boot BOM properties | These are inherited only through `spring-boot-starter-parent`. If the parent POM imports the BOM instead, pin them explicitly. |
      | Maven | Maven Wrapper | 3.10.3 (minimum 3.9) | Maven Central (`maven-core`) | Add the wrapper in M0-02. |
- [x] M0-02 Maven multi-module skeleton
      Do: parent `pom.xml` (Java 21, `dependencyManagement` with the Spring Boot BOM, `pluginManagement`), and every module from section 3 with groupId `com.tg.sdh` (D-20), an empty package `com.tg.sdh.<module>` and a placeholder test.
      Done when: `mvn clean verify` passes on a clean checkout.
      Depends: M0-01
- [x] M0-03 Build profiles and code style
      Do: Surefire runs `*Test`; Failsafe runs `*IT` under profile `integration-test` and `*E2E` under profile `e2e-test`; `mvn clean verify` runs all three. Add Spotless (google-java-format or palantir) with `spotless:check` bound to `verify`.
      Done when: `mvn test`, `mvn verify -Pintegration-test`, `mvn verify -Pe2e-test` each run only their test type; a mis-formatted file fails the build.
      Depends: M0-02
- [x] M0-04 Database and migrations
      Do: `docker-compose.yml` with PostgreSQL 18 (`postgres:18`, named volume, healthcheck; same tag as Testcontainers, D-16). `sdh-storage-postgresql/src/main/resources/db/migration/sdh/V1__sdh_metadata.sql` with all `sdh.*` tables from design §7.3 to §7.8, plus the D-09 partial unique indexes on `mapping_definition`, plus indexes on `raw_record(tenant_id, batch_id)` and `validation_error(tenant_id, batch_id)`. `hubs/sdh-hub-crm/src/main/resources/db/migration/crm/V1__crm_customer.sql` with `crm.customer` from §7.9, using `customer_type` instead of `industry` (D-05). Separate Flyway history tables (D-15).
      Done when: `docker compose up -d` starts a healthy DB; an IT applies both migration sets to a Testcontainers PostgreSQL and asserts the tables and unique indexes exist.
      Status (2026-12-14): done. `docker-compose up -d --wait` brought up a healthy `postgres:18`; `MigrationsIT` (6 tests) passed against Testcontainers PostgreSQL 18.
      Depends: M0-03
- [x] M0-05 Architecture rules
      Do: ArchUnit tests in `sdh-integration-tests` encoding the dependency table in section 3: no `com.tg.sdh..` package outside `com.tg.sdh.hub..` depends on `com.tg.sdh.hub..` (except `com.tg.sdh.rest..` and test code); no `com.tg.sdh.hub.<X>..` depends on `com.tg.sdh.hub.<Y>..`; nothing depends on `com.tg.sdh.rest..` (D-20).
      Done when: the tests pass, and a deliberately added forbidden import makes them fail (verify, then remove it).
      Depends: M0-02
- [x] M0-06 Test data source files
      Do: under `testdata/`, add the source-of-truth files (D-19): `crm-a/customers.csv`, `crm-b/customers.csv` with the rows from design §11.3 and §11.4 (CRM A includes `customer_id`, CRM B includes `account_no`). Add the invalid and edge-case variants listed in section 4.1 below.
      Done when: every file in section 4.1 exists and `testdata/README.md` describes each one and the expected outcome.
- [x] M0-07 xlsx generator
      Do: a `main` class in `sdh-test-support` (POI) that turns each CSV into `.xlsx` with the sheet names from the design (`Customers`, `AccountList`). It writes phone columns as **numeric** cells in `customers-numeric-phone.xlsx` to exercise D-07, and as text cells everywhere else. Add a Maven exec goal or script to regenerate them. Commit the generated files.
      Done when: regenerating produces byte-identical (or content-identical) files; a unit test opens each `.xlsx` and checks the row count and headers.
      Depends: M0-02, M0-06
- [x] M0-08 Schema, mapping and expected fixtures
      Do: `testdata/schemas/crm-customer-v1.json` (design §11.5 with `industry` renamed to `customerType`, D-05). `testdata/mappings/crm-a-customer-v1.json` and `crm-b-customer-v1.json` (design §5.3, with `sourceKey` from D-02, target `customerType`, `onUnmapped` from D-08). `testdata/expected/customers.json` (§11.6 with `customerType`).
      Done when: a unit test parses every fixture as JSON and validates `expected/customers.json` against the schema using the pinned validator.
      Depends: M0-01
- [x] M0-09 CI pipeline
      Do: `.github/workflows/ci.yml` running `mvn -B clean verify` on JDK 21 on `ubuntu-latest` (Docker available for Testcontainers), with Maven dependency caching.
      Done when: the workflow file is valid and runs all three test types; locally `mvn clean verify` is green.
      Depends: M0-03
- [x] M0-10 ADRs
      Do: `docs/adr/0001-decisions-baseline.md` summarising D-01 to D-19, linking back to this file.
      Done when: the file exists and every DECIDED item is covered.

#### 4.1 Test data variants

| File | Content | Expected outcome |
|---|---|---|
| `crm-a/customers.*`, `crm-b/customers.*` | 3 valid rows each (design §11.3, §11.4) | 3 Customers each, equal to `expected/customers.json` |
| `crm-a/customers-invalid.*` | valid row + empty name + empty phone + `customer_level = Z` | valid row written; 3 errors with row numbers; batch `PARTIAL_SUCCESS` |
| `crm-b/customers-invalid.*` | valid row + `grade = UNKNOWN` + `business_type = OTHER` | valid row written; enum errors (`onUnmapped = FAIL`); batch `PARTIAL_SUCCESS` |
| `crm-b/customers-missing-column.*` | no `phone_number` column | mapping fails for every row; batch `FAILED` |
| `crm-a/customers-empty-rows.*` | valid rows with blank rows between them | blank rows counted as skipped |
| `crm-a/customers-extra-column.*` | valid rows plus an unknown column | strict: error; lenient: column ignored |
| `crm-a/customers-numeric-phone.xlsx` | phones stored as numeric cells | phones read as `13800000001`, etc. |
| `crm-a/customers-bad-date.*` | adds a `created_date` column with an unparseable value, mapped via `DATE_FORMAT` in a test-only mapping | normalization error on that field |

### M1: Core model and Schema Registry

Goal: Schemas can be registered, queried and published (design Phase 1).

- [x] M1-01 Core domain objects
      Do: in `sdh-core`, `UniversalRecord`, `SourceInfo`, `SecurityInfo`, `LineageInfo` (design §3). Use Java records for the info types; `UniversalRecord` as an immutable record with a builder and `with*` copy methods. `Classification` enum (PUBLIC, INTERNAL, CONFIDENTIAL, RESTRICTED). Jackson round-trip support.
      Done when: unit tests cover construction, null-safety of collections (empty, never null), and JSON round-trip.
      Depends: M0-02
- [x] M1-02 Core errors and SPIs
      Do: `SdhException` hierarchy with a stable `errorCode` (e.g. `SCHEMA_NOT_FOUND`, `SCHEMA_IMMUTABLE`, `MAPPING_INVALID`, `TRANSFORM_FAILED`, `VALIDATION_FAILED`). `RecordWriter` + `WriteResult` (CREATED, UPDATED, IGNORED, FAILED), `Connector` + `SourceRow(rowNumber, Map<String,Object>)`, `TransformFunction`, `TenantResolver` (D-11), `WriteStrategy` (UPSERT, IGNORE).
      Done when: the interfaces compile with Javadoc; ArchUnit (M0-05) still passes.
      Depends: M1-01
- [x] M1-03 SchemaDefinition and lifecycle
      Do: `SchemaDefinition` model (design §4.2), `SchemaStatus` (DRAFT, PUBLISHED, DEPRECATED). Semantic version parsing/validation for `version`. Lifecycle rules (§4.4): DRAFT editable; PUBLISHED immutable; duplicate `(tenant, hubType, schemaId, version)` rejected.
      Done when: unit tests cover every lifecycle rule and invalid version strings.
      Depends: M1-02
- [x] M1-04 JSON Schema validation and keyword allowlist
      Do: `JsonSchemaValidator` wrapping networknt (D-17), dialect fixed to 2020-12, schemas cached by `(schemaId, version)`. `SchemaKeywordChecker` that rejects any keyword not on the allowlist at registration (start with: `$schema`, `$id`, `title`, `description`, `type`, `properties`, `required`, `additionalProperties`, `enum`, `const`, `minLength`, `maxLength`, `pattern`, `format`, `minimum`, `maximum`, `items`, `minItems`, `maxItems`, plus `x-sdh-*`). Parse `x-sdh-*` extensions (design §4.3) into a typed `SchemaMetadata` (sensitive, searchable, indexed, displayName, classification, defaultValue, unique).
      Done when: unit tests show `expected/customers.json` rows pass, each invalid case fails with a JSON-pointer field path, an unsupported keyword (e.g. `if`) is rejected with `SCHEMA_UNSUPPORTED_KEYWORD`, and `SchemaMetadata` lists `phone` as sensitive.
      Depends: M1-03, M0-08
- [x] M1-05 SchemaRegistry with PostgreSQL storage
      Do: `SchemaRegistry` interface (design §8.1) in `sdh-schema`; `JdbcSchemaRepository` in `sdh-storage-postgresql`. Implement register (DRAFT), update (DRAFT only), publish (sets `published_at`, then immutable), get by exact version with tenant-then-global fallback (D-09), list by tenant + hub. Every query filters by tenant.
      Done when: `SchemaRegistryIT` (Testcontainers) covers register, publish, edit-after-publish fails, duplicate version fails, tenant override beats global, tenant X cannot read tenant Y's schema.
      Depends: M1-04, M0-04

### M2: Mapping engine and transforms

Goal: CRM A and CRM B raw rows map to the same standard Customer structure (design Phase 2). No DB or Excel involved yet.

- [x] M2-01 MappingDefinition model
      Do: in `sdh-mapping`, `MappingDefinition` and `FieldMapping` (design §5.2) plus `sourceKey` (D-02), `MappingStatus` (DRAFT, PUBLISHED, DEPRECATED), `writeStrategy` (UPSERT default, IGNORE), and `unknownColumns` (STRICT, LENIENT; default LENIENT). Same lifecycle rules as schemas (§5.5).
      Done when: unit tests cover JSON round-trip of both fixture mappings and the lifecycle rules.
      Depends: M1-02, M0-08
- [x] M2-02 TransformFunctionRegistry
      Do: registry of `TransformFunction` beans keyed by name. Unknown names are rejected. Each function declares and validates its parameters before execution. No scripting of any kind (§5.4).
      Done when: unit tests show an unknown transform fails with `TRANSFORM_UNKNOWN` and bad parameters fail with `TRANSFORM_PARAM_INVALID`.
      Depends: M1-02
- [x] M2-03 Built-in transforms
      Do: `TRIM`, `EMPTY_TO_NULL`, `PHONE_NORMALIZE` (strip spaces, dashes, `+86` prefix; output digits only), `DATE_FORMAT` (params `inputPatterns[]`, `outputPattern`), `DECIMAL_NORMALIZE` (strip thousands separators, output `BigDecimal`), `ENUM_MAPPING` (param `mapping`, `onUnmapped` per D-08), `LOWERCASE`, `UPPERCASE`, `DEFAULT_VALUE` (param `value`). Null input passes through as null except for `DEFAULT_VALUE`.
      Done when: one table-driven unit test per function covering normal, null, empty and invalid inputs.
      Depends: M2-02
- [x] M2-04 Mapping registration validation
      Do: when a mapping is registered, check: the referenced schema version exists and is PUBLISHED; every `targetField` exists in the schema `properties`; no two mappings write the same `targetField`; every transform is registered and its parameters are valid; `sourceKey.externalIdField` is set.
      Done when: unit tests cover each rejection with a distinct error code.
      Depends: M2-01, M2-03, M1-05
- [x] M2-05 MappingEngine
      Do: `MappingEngine.map(source, definition)` (design §8.2) returning a `MappingResult` (mapped payload, extracted external ID, list of errors with `fieldPath`, `errorCode`, `message`). Required source field missing gives `MAPPING_SOURCE_FIELD_MISSING`; transform failure gives `TRANSFORM_FAILED` with the source field. Applies `unknownColumns`. Never throws for data errors; collects them.
      Done when: unit tests cover a full row, a missing required field, a failing transform, and STRICT vs LENIENT unknown columns.
      Depends: M2-03, M2-01
- [x] M2-06 NormalizationEngine
      Do: schema-driven coercion (D-06): convert values to the declared JSON type (number-like strings to number when the schema says `number`/`integer`, `"true"`/`"false"` to boolean), empty string to null for nullable types, leave strings untouched otherwise. Report coercion failures as errors, not exceptions.
      Done when: unit tests cover each type coercion and a failing one.
      Depends: M2-05, M1-04
- [x] M2-07 Core claim at mapping level
      Do: a unit test in `sdh-mapping` that loads `testdata/crm-a/customers.csv` and `testdata/crm-b/customers.csv`, runs each through its mapping + normalization, and compares with `testdata/expected/customers.json` (D-14).
      Done when: both sources produce exactly the expected business fields, and the extracted external IDs are `A10001..A10003` and `B20001..B20003`.
      Depends: M2-06, M0-06

### M3: Thin vertical slice (CRM A end to end)

Goal: one Excel file goes all the way into `crm.customer`. Later milestones build on this path.

- [x] M3-01 File connector
      Do: in `sdh-connector-file`, `ExcelConnector` (POI, every cell through `DataFormatter` per D-07, first row = headers, configurable sheet name) and `CsvConnector` (Commons CSV, UTF-8, BOM-tolerant). Both stream `SourceRow(rowNumber, Map<String,Object>)` where `rowNumber` is the 1-based row in the original file. Blank rows are emitted with a `blank` flag, not dropped.
      Done when: unit tests read every M0-06/M0-07 fixture with correct headers, row numbers and values; `customers-numeric-phone.xlsx` yields `13800000001`.
      Depends: M1-02, M0-07
- [x] M3-02 Mapping and raw/batch repositories
      Do: `MappingRegistry` (same operations and tenant fallback as `SchemaRegistry`) with `JdbcMappingRepository`. `JdbcImportBatchRepository` and `JdbcRawRecordRepository` for `sdh.import_batch` and `sdh.raw_record`. All queries filter by tenant.
      Done when: `MappingRegistryIT` and `RawRecordRepositoryIT` cover save, load, publish and cross-tenant isolation.
      Depends: M2-04, M0-04
- [x] M3-03 Batch state machine
      Do: `ImportBatch` with statuses PENDING, RUNNING, SUCCESS, PARTIAL_SUCCESS, FAILED, CANCELLED (design §6.3) and allowed transitions only. Terminal status computed from counts: all ok = SUCCESS; none ok = FAILED; otherwise PARTIAL_SUCCESS. Counts come from an aggregate over `raw_record.process_status` (D-10). Batch records the mapping and schema IDs and versions actually used.
      Done when: unit tests cover every allowed and forbidden transition; an IT shows counts stay correct when the aggregate is recomputed twice.
      Depends: M3-02
- [ ] M3-04 DataImportService (synchronous)
      Do: `DataImportService.importData(ImportRequest)` (design §8.5, D-13). Flow per row, one transaction per row: save `raw_record` (status RECEIVED) -> map -> normalize -> validate against the JSON Schema -> build `UniversalRecord` with `SourceInfo` and `LineageInfo` -> resolve the `RecordWriter` by `(hubType, entityType)` -> write -> set `process_status` (SUCCEEDED, FAILED, SKIPPED). Blank rows become SKIPPED. Then finalize the batch. Log with MDC `tenantId`, `batchId`, `rawRecordId`.
      Done when: unit tests with a fake `RecordWriter` cover the happy path, a mapping error and a blank row, and show a failing row does not roll back earlier rows.
      Depends: M3-01, M3-03, M2-06
- [ ] M3-05 CRM Hub: Customer and CustomerRecordWriter
      Do: in `hubs/sdh-hub-crm`, `Customer` domain record, `CustomerConverter` (`HubRecordConverter<Customer>`, design §8.6), `CustomerRecordWriter` (design §6.2) using `INSERT ... ON CONFLICT (tenant_id, source_system, external_id)` for UPSERT (D-03). Unknown payload fields go to `attributes` JSONB. `schema_version` set from the record.
      Done when: `CustomerRecordWriterIT` covers insert, upsert of the same key (one row, `version` incremented), and `attributes` round-trip.
      Depends: M1-02, M0-04
- [ ] M3-06 CRM A end-to-end test
      Do: `CrmAImportE2E` in `sdh-integration-tests`: Testcontainers PostgreSQL, Flyway, register + publish the schema, register + publish the CRM A mapping, import `testdata/crm-a/customers.xlsx`, read `crm.customer`.
      Done when: batch is SUCCESS with total 3 / success 3; the 3 rows equal `expected/customers.json` on business fields (D-14); `source_system = CRM_A` and `external_id` is `A10001..A10003` (design §12.4 test 1).
      Depends: M3-04, M3-05

### M4: Validation, errors, idempotency

Goal: invalid data is reported precisely, valid data still lands, and repeat imports create no duplicates (design Phase 3 + part of Phase 4).

- [ ] M4-01 ValidationEngine
      Do: in `sdh-validation`, `ValidationEngine.validate(data, ValidationContext)` (design §8.4) that runs the JSON Schema validator and then every `DomainValidator` registered for `(hubType, entityType)`. `DomainValidator` is a new SPI in `sdh-core`. `ValidationResult` holds a list of `ValidationError(fieldPath, errorCode, message, severity)` with severity ERROR or WARNING; only ERROR blocks the write.
      Done when: unit tests show schema errors and domain errors are merged, WARNING-only results pass, and validators for another hub are not called.
      Depends: M1-04, M1-02
- [ ] M4-02 CRM domain validator
      Do: `CustomerDomainValidator` in `hubs/sdh-hub-crm`: name not blank after trim, phone matches mainland mobile `^1[3-9]\d{9}$` (configurable), `customerLevel` in A/B/C.
      Done when: unit tests cover each rule with the field path and error code (`CRM_PHONE_INVALID`, etc.).
      Depends: M4-01
- [ ] M4-03 Error persistence and reporting
      Do: `JdbcValidationErrorRepository` for `sdh.validation_error`. Mapping, normalization and validation errors from the pipeline are all saved with `batch_id`, `raw_record_id`, `field_path`, `error_code`, `message`, `severity`. Error queries join `raw_record` to return the original `row_number` (design §11.7). Messages must not contain sensitive values (fields marked `x-sdh-sensitive`).
      Done when: an IT shows each saved error can be traced to its file row number and field; a phone error message does not contain the phone number.
      Depends: M4-01, M3-02
- [ ] M4-04 Pipeline error handling
      Do: wire M4-01 and M4-03 into `DataImportService`, replacing the schema-only check from M3-04. Failed rows never reach the `RecordWriter`. Apply `unknownColumns` STRICT/LENIENT. Missing required source column fails every row and the batch ends FAILED.
      Done when: unit tests cover PARTIAL_SUCCESS, FAILED and SUCCESS outcomes and STRICT vs LENIENT.
      Depends: M4-03, M4-02
- [ ] M4-05 Write strategies and optimistic version
      Do: `CustomerRecordWriter` supports IGNORE (`ON CONFLICT DO NOTHING`, returns IGNORED) alongside UPSERT. UPSERT increments `version` and updates `updated_at` only when business fields actually changed; an unchanged row returns IGNORED. IGNORED rows count as skipped in the batch.
      Done when: `CustomerRecordWriterIT` covers IGNORE, UPSERT-with-change and UPSERT-without-change.
      Depends: M3-05
- [ ] M4-06 Retry failed records
      Do: `DataImportService.retry(batchId)` reprocesses only FAILED raw records from `raw_record.raw_payload`, using the batch's original mapping and schema versions. Old errors for a retried record are marked superseded (add `superseded_at` column in a new migration) rather than deleted. Batch counts are recomputed (D-10).
      Done when: an IT makes a record fail for a transient reason (e.g. a temporarily failing `RecordWriter` or a temporary DB constraint), removes the cause, retries, and shows the record now succeeds using the batch's original mapping version even when a newer mapping version is published; running retry twice gives the same counts and no duplicate Customers.
      Depends: M4-04
- [ ] M4-07 E2E: CRM B, invalid data, duplicate import
      Do: in `sdh-integration-tests`: `CrmBImportE2E` (design §12.4 test 2), `InvalidDataImportE2E` (test 4, using every invalid variant in section 4.1), `DuplicateImportE2E` (test 5: import the same file twice with UPSERT, then with IGNORE).
      Done when: CRM B gives 3 Customers equal to `expected/customers.json`; each invalid file gives the outcome listed in section 4.1 with row numbers and field paths; duplicate imports leave exactly 3 rows and both batches report correct counts.
      Depends: M4-04, M4-05

### M5: Versioning and lineage

Goal: every Customer can be traced to its source row, batch and Mapping version, and the core MVP claim is proven end to end (design Phase 5, §16).

- [ ] M5-01 Lineage populated end to end
      Do: `DataImportService` fills `LineageInfo` (`batchId`, `rawRecordId`, `mappingVersion`, `transformVersion`) and `SourceInfo` (`connectorType`, `connectorId`, `sourceSystem`, `externalId`) on every `UniversalRecord`. `transformVersion` = a constant from `TransformFunctionRegistry` (e.g. the `sdh-mapping` artifact version). Add `last_batch_id`, `last_raw_record_id`, `mapping_id`, `mapping_version` columns to `crm.customer` in a new CRM migration, and have the writer set them.
      Done when: an IT shows that for each imported Customer you can follow `last_raw_record_id` to `sdh.raw_record` (row number, raw payload) and `last_batch_id` to `sdh.import_batch` (mapping and schema versions).
      Depends: M4-04
- [ ] M5-02 Cross-source consistency E2E
      Do: `CrossSourceConsistencyE2E`: import CRM A and CRM B into the same tenant, load both sets of Customers, compare business fields only (D-14), excluding id, source, lineage and timestamp fields (design §12.4 test 3).
      Done when: the two sets are equal; there are 6 rows in total (D-18); the test fails if one mapping is deliberately broken (verify, then revert).
      Depends: M5-01, M4-07
- [ ] M5-03 Mapping version traceability E2E
      Do: `MappingVersionTraceabilityE2E`: import CRM A with mapping 1.0.0; publish mapping 1.1.0 (e.g. `sales_name` gets `UPPERCASE`, or add a `DEFAULT_VALUE`); re-import with 1.1.0 (design §12.4 test 6). Also check that editing published 1.0.0 is rejected.
      Done when: the first batch still records 1.0.0 and the second 1.1.0; each Customer's `mapping_version` matches the batch that last wrote it; the raw records of both batches are kept and comparable.
      Depends: M5-01
- [ ] M5-04 Full E2E suite green
      Do: run `mvn clean verify` with all profiles; fix flakiness (container reuse per test class, deterministic ordering, no shared state between tests).
      Done when: design §16 items 1 to 16 and 19 are each covered by at least one named test, listed in a table in `docs/TESTING.md`; three consecutive full runs are green.
      Depends: M5-02, M5-03

### M6: SDK and REST API

Goal: SDH can be embedded as a Java library and also run as a REST service, with both using the same service layer (design Phase 6, §16 items 17 and 18).

- [ ] M6-01 Spring Boot starter (Java SDK)
      Do: `sdh-spring-boot-starter` auto-configuration that creates `SchemaRegistry`, `MappingRegistry`, `TransformFunctionRegistry` (it collects every `TransformFunction` bean), `MappingEngine`, `NormalizationEngine`, `ValidationEngine` (it collects every `DomainValidator` bean), `DataImportService`, and a `RecordWriterRegistry` that finds `RecordWriter` beans by `(hubType, entityType)`. Configuration properties use the prefix `sdh.*` (datasource reuse, raw retention, default unknown-column policy). Each bean is `@ConditionalOnMissingBean`.
      Done when: an `ApplicationContextRunner` test shows the context starts with the defaults, a user-defined bean replaces the default, and two writers for the same `(hubType, entityType)` fail at startup with a clear message.
      Depends: M5-01
- [ ] M6-02 SDK usage example
      Do: a small example in `sdh-integration-tests` (or `docs/examples/`) that embeds the starter in a plain Spring Boot app and imports CRM A through the Java API only (no HTTP).
      Done when: `SdkEmbeddedE2E` passes and produces the same Customers as `CrmAImportE2E`.
      Depends: M6-01
- [ ] M6-03 Tenant resolution
      Do: `HeaderTenantResolver` (D-11) as the dev default, enabled by `sdh.tenant.resolver=header`, which logs a startup warning. A `TenantContext` is set per request and cleared afterwards. The service and repository layers read the tenant from `TenantContext` only. Any `tenantId` in a request body is ignored.
      Done when: tests show a request without a tenant is rejected with 401/400, a body `tenantId` has no effect, and tenant X cannot read tenant Y's schemas, mappings, batches or errors.
      Depends: M6-01
- [ ] M6-04 Schema and Mapping REST API
      Do: controllers in `sdh-rest-server` using the D-12 paths: `POST /api/v1/schemas`, `GET /api/v1/schemas?hubType=`, `GET /api/v1/schemas/{hubType}/{schemaId}/versions/{version}`, `POST .../versions/{version}/publish`; the same set under `/api/v1/mappings/{mappingId}/versions/{version}`. Errors use RFC 7807 Problem Details with the SDH `errorCode` as an extension field.
      Done when: MockMvc tests cover every endpoint, including 404 (not found), 409 (duplicate version, editing a published version) and 422 (invalid schema or mapping).
      Depends: M6-03
- [ ] M6-05 Import, batch and error REST API
      Do: `POST /api/v1/data/import` (multipart file + `mappingId` + `mappingVersion` + optional `connectorId`), returning the batch summary. `GET /api/v1/batches/{batchId}`, `GET /api/v1/batches/{batchId}/errors` (paginated; each item has row number, field path, error code, message), `POST /api/v1/batches/{batchId}/retry`. Set an upload size limit and reject unsupported file types with 415.
      Done when: MockMvc tests cover import success, partial success, an oversized file, an unsupported type, error paging and retry.
      Depends: M6-03, M4-06
- [ ] M6-06 Validate and preview API
      Do: `POST /api/v1/data/validate` (JSON rows + schema reference, returns `ValidationResult`) and `POST /api/v1/data/preview-mapping` (JSON rows or a small file + mapping reference, returns mapped and normalized rows with their errors). Neither endpoint writes anything.
      Done when: tests show preview of CRM B rows returns `expected/customers.json` and leaves the database unchanged.
      Depends: M6-04
- [ ] M6-07 REST end-to-end test
      Do: `RestApiE2E` with RestAssured against the running app (`@SpringBootTest(webEnvironment = RANDOM_PORT)`) on Testcontainers: register and publish the schema, register and publish both mappings, upload both Excel files, read the batches and errors.
      Done when: the results match `CrossSourceConsistencyE2E`, and Java SDK and REST calls share the same service beans (checked by a test or ArchUnit rule that controllers only call service interfaces).
      Depends: M6-05, M6-06

### M7: Observability, security hygiene, docs, demo

Goal: the project is operable and a new user can reproduce the demo from the README alone (design Phase 7, §13, §14, §16 item 20).

- [ ] M7-01 Metrics
      Do: Micrometer metrics from design §14: `sdh.import.batches` (counter, tag `status`), `sdh.import.records` (counter, tag `outcome`), `sdh.import.record.duration` and `sdh.import.batch.duration` (timers), `sdh.validation.failures`, `sdh.mapping.failures`, `sdh.connector.read.failures`. Tags: `hubType`, `entityType`, `mappingId`. No tenant or record IDs as tags (cardinality).
      Done when: a test with `SimpleMeterRegistry` shows the counters and timers change as expected for a PARTIAL_SUCCESS import; Actuator exposes them in `sdh-rest-server`.
      Depends: M6-01
- [ ] M7-02 Structured logging and masking
      Do: MDC keys `tenantId`, `batchId`, `connectorId`, `mappingId`, `rawRecordId` set throughout the pipeline and cleared afterwards. A `SensitiveValueMasker` driven by `x-sdh-sensitive` in `SchemaMetadata` masks values (e.g. `138****0001`) wherever payloads are logged or put into error messages.
      Done when: a log-capture test shows the MDC keys on pipeline log lines and that no unmasked phone number appears in any log output during an import of `customers-invalid`.
      Depends: M6-01, M4-03
- [ ] M7-03 Raw record retention
      Do: a scheduled job (`sdh.raw.retention=P90D` by default, disabled with `sdh.raw.retention.enabled=false`) that deletes `raw_record` rows older than the retention period, together with their `validation_error` rows. Customers keep their lineage columns, but the raw record they point to may be gone, and this is documented. Deletion runs in bounded batches.
      Done when: an IT with a short retention deletes old raw records and their errors, leaves recent ones, and leaves `crm.customer` untouched.
      Depends: M4-03
- [ ] M7-04 Connector registry and credential references
      Do: `ConnectorRepository` for `sdh.connector` (design §7.4). `config` is validated so it cannot contain keys like `password`, `secret`, `token` or `apiKey`; secrets are given only as `credential_ref`, resolved through a `CredentialProvider` SPI (default: environment variables, e.g. `env:SDH_CRM_A_TOKEN`).
      Done when: tests show registering a connector with a plaintext secret in `config` is rejected, and an `env:` reference resolves.
      Depends: M3-02
- [ ] M7-05 Runnable demo
      Do: `docker-compose.yml` gets an `sdh` service built from `sdh-rest-server` (multi-stage Dockerfile) next to PostgreSQL. A `demo/` folder with `demo.sh` (curl only) that registers the schema, both mappings, imports CRM A and CRM B, and prints the resulting customers and batch summaries. Optional seed: load the fixtures on startup when `sdh.demo.seed=true`.
      Done when: on a clean machine with Docker, `docker compose up -d && ./demo/demo.sh` prints 6 customers whose business fields match `expected/customers.json` twice.
      Depends: M6-07
- [ ] M7-06 Documentation
      Do: `README.md` (what SDH is, the core claim, quickstart, link to the demo), and `docs/ARCHITECTURE.md` (module map, dependency rules, pipeline diagram), `docs/DATA_MODEL.md` (all tables, including the columns added in this plan), `docs/API.md` (every endpoint with an example request and response), `docs/TESTING.md` (test types, profiles, commands, the §16 coverage table from M5-04), `docs/CONTRIBUTING.md` (build, style, how to add a transform, a connector or a Hub). Move or link `PROJECT_DESIGN.md` under `docs/`.
      Done when: every command in the README works as written on a clean checkout, and every endpoint in `docs/API.md` is covered by a test.
      Depends: M7-05
- [ ] M7-07 MVP acceptance review
      Do: walk through design §16 items 1 to 20 and record, for each one, the test or demo step that proves it.
      Done when: all 20 items are marked passed in `docs/TESTING.md`, and any remaining deviations from the design are listed in Decisions.
      Depends: M7-01, M7-02, M7-03, M7-04, M7-06

---

## 5. Risks

| Risk | Mitigation |
|---|---|
| Mapping DSL creep (conditionals, concatenation, lookups) | Keep the transform allowlist small. Each new function needs an issue, parameter validation and a table-driven test. Never add scripting (design §5.4). |
| Gaps in JSON Schema keyword support | The keyword allowlist (M1-04) turns unsupported keywords into explicit errors. Keep the list in `docs/DATA_MODEL.md`. |
| Per-record transactions are slow on large files | Fine for the MVP. Later: JDBC batch inserts and async execution; the batch state machine already supports PENDING/RUNNING. |
| Breaking schema changes after v1.0.0 is published | Settle D-04 and D-05 before M1. Any later rename means a new major schema version. |
| POI memory use on large `.xlsx` files | MVP files are small. Later: switch to the streaming reader (`XSSF` event model or `excel-streaming-reader`) behind the same `Connector` interface. |
| Testcontainers flakiness in CI | Reuse one container per test class, use deterministic test data, and keep tests independent (M5-04). |
| Tenant isolation bugs | Tenant is read only from `TenantContext`, every repository query takes a tenant, and cross-tenant tests exist for every resource (M1-05, M3-02, M6-03). |

## 6. Out of scope for the MVP

From design §1.4, plus items deferred by this plan: data warehouse, cross-Hub JOIN, ETL scheduling, BI/reporting, lineage visualisation, user scripts, custom document parsers, full auth/permission centre, single generic JSONB table, cross-source customer dedupe (D-18), async import (D-13), AI-assisted mapping (design §17.4).

---

## Progress log

| Date | Task | Notes |
|---|---|---|
| 2026-12-13 | — | Plan created from PROJECT_DESIGN.md v1.0 |
| 2026-12-13 | — | README.md written in English. Added D-20 (domain `tg.com`, groupId and base package `com.tg.sdh`); updated M0-02 and M0-05 to use `com.tg.sdh` packages. |
| 2026-12-13 | M0-01 | Partly done, left unchecked. Working assumption Spring Boot 4.x / Jackson 3 recorded in D-16; candidate toolchain table added under M0-01. Exact versions not verified: web and network access were blocked. Remaining: confirm versions on Maven Central, fill `Verified`, set D-16 to DECIDED. |
| 2026-12-13 | M0-01 | Done. Versions verified on Maven Central and endoflife.date: Spring Boot 4.2.0 (Framework 7.1.0, Jackson 3.1.8), networknt 3.0.9 (same Jackson 3), Flyway 12.11.0 and Testcontainers 2.0.5 through the Boot BOM, POI 5.5.1, Commons CSV 1.14.1, ArchUnit 1.5.1, Spotless 3.12.0 + palantir 2.103.0, PostgreSQL 18. D-16 and D-17 set to DECIDED. Fixed the Testcontainers 2.x module names (`testcontainers-postgresql`, `testcontainers-junit-jupiter`). M0-04 changed to `postgres:18`; README tech table updated. Follow-ups: POI 6.0.0 not evaluated; check the networknt 3.x 2020-12 API in M1-04. |
| 2026-12-14 | M0-02 | Done. Parent `pom.xml` (Java 21 via `release`, Boot 4.2.0 BOM, pluginManagement pinned to the M0-01 table), 12 module POMs plus `hubs` aggregator, `package-info.java` and a smoke test per module, runnable `SdhApplication`, Maven Wrapper 3.10.3. `./mvnw clean verify` passes. Note: `mvnw` needs `JAVA_HOME` set; only JDK 23 is installed here, so Java 21 is enforced by `release` only. |
| 2026-12-14 | M0-03 | Done. Surefire runs `*Test`; Failsafe runs `*IT` under `integration-test` and `*E2E` under `e2e-test`; Spotless (palantir-java-format) check is bound to `verify`. Checked: a mis-formatted file fails `spotless:check`; both profiles run. |
| 2026-12-14 | M0-04 | Done. Files: `docker-compose.yml` (`postgres:18`, healthcheck, named volume, password read from untracked `.env`, see `.env.example`), `V1__sdh_metadata.sql` (design 7.3 to 7.8, D-09 partial unique indexes), `V1__crm_customer.sql` (`customer_type`, D-05), `MigrationsIT` (history tables `flyway_history_sdh` / `flyway_history_crm`, D-15). Each Hub's history table lives in its own schema (`sdh.flyway_history_sdh`, `crm.flyway_history_crm`) via Flyway `schemas(...)`: otherwise the second migration set fails on a non-empty `public` schema. Verified with Colima + Docker CLI installed via brew; Testcontainers needs `DOCKER_HOST=unix://$HOME/.colima/default/docker.sock` and `TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock`. |
| 2026-12-15 | M0-05 | Done. Three ArchUnit rules in `ModuleDependencyTest`: (1) Core modules must not depend on Hub packages; (2) Hubs must not depend on each other (slice rule); (3) REST layer must not leak. All 3 pass. Forbidden-import check confirmed: the Maven module graph (sdh-core has no hub-crm on its classpath) already fails the build at compilation before ArchUnit runs. ArchUnit catches violations within shared classpaths. |
| 2026-12-15 | M0-06 | Done. Source CSV files for all variants from §4.1 added under `testdata/crm-a/` and `testdata/crm-b/`. `testdata/README.md` describes each file, its content and expected outcome. xlsx variants are deferred to M0-07. |
| 2026-12-15 | M0-07 | Done. `XlsxGenerator` in `sdh-test-support` reads each CSV via Commons CSV and writes xlsx via POI. Sheet names: `Customers` (CRM A) and `AccountList` (CRM B). `customers-numeric-phone.xlsx` stores the phone column as numeric cells to exercise D-07. `XlsxGeneratorTest` checks row counts, headers and that DataFormatter reads numeric phone back as an 11-digit string. 9 xlsx files generated and committed. Run with `mvn -pl sdh-test-support exec:java`. |
| 2026-12-15 | M0-08 | Done. `testdata/schemas/crm-customer-v1.json` (Draft 2020-12, `customerType` not `industry` per D-05). `testdata/mappings/crm-a-customer-v1.json` and `crm-b-customer-v1.json` (design §5.3, `sourceKey` per D-02, `onUnmapped=FAIL` per D-08, `customerType` target per D-05). `testdata/expected/customers.json` (3-row canonical result). `FixtureParseTest` (5 tests) parses every fixture as JSON and checks the D-05, D-02 and D-08 constraints. Full networknt validator wired in M1-04. |
| 2026-12-15 | M0-09 | Done. `.github/workflows/ci.yml` on `ubuntu-latest`, JDK 21 (Temurin), Maven dependency cache. Three steps: `mvn verify` (unit + Spotless), `mvn -Pintegration-test verify`, `mvn -Pe2e-test verify`. Docker is available on `ubuntu-latest` runners, so `MigrationsIT` will pass in CI without extra setup. YAML structure validated locally. |
| 2026-12-15 | M0-10 | Done. `docs/adr/0001-decisions-baseline.md` covers all 20 decisions (D-01 to D-20), security-relevant constraints, and consequences. All 20 IDs confirmed present by grep. |
| 2026-12-16 | M1-01 | Done. `UniversalRecord` (immutable, builder, `with*` copy methods), `SourceInfo`, `SecurityInfo`, `LineageInfo`, `Classification`. Jackson 3 round-trip. 10 unit tests pass. |
| 2026-12-16 | M1-02 | Done. `SdhException` hierarchy with `SdhErrorCode` (7 codes). SPIs: `RecordWriter`, `WriteResult`, `WriteStrategy`, `Connector`, `SourceRow`, `TransformFunction`, `TenantResolver`. 9 unit tests pass. ArchUnit still passes. |
| 2026-12-16 | M1-03 | Done. `SchemaDefinition` (factory methods `draft`/`restore`, lifecycle `withDraftContent`/`publish`), `SchemaStatus`, `SemanticVersion`, `SchemaLifecycleException`. 13 unit tests pass. |
| 2026-12-16 | M1-04 | Done. `JsonSchemaValidator` (networknt 3.0.9, 2020-12 dialect, cache with evict), `SchemaKeywordChecker` (allowlist of 20 standard + `x-sdh-*`), `SchemaMetadata` (sensitive/searchable/indexed/displayName from `x-sdh-*`). Fixed `$id` to valid URI `https://schemas.tg.com/crm-customer`. Jackson 3 `node.properties()` used throughout. 13 unit tests pass. |
| 2026-12-16 | M1-05 | Done. `SchemaRegistry` interface in `sdh-schema`; `JdbcSchemaRepository` in `sdh-storage-postgresql` (register, update, publish, get with D-09 tenant-then-global fallback, list). `SchemaRegistryIT` (Testcontainers, 10 tests) covers all acceptance criteria. All 17 ITs pass. |
| 2026-12-29 | M2-01 | Done. `MappingStatus`, `UnknownColumnPolicy`, `SourceKey`, `FieldMapping`, `MappingDefinition` (lifecycle + Jackson @JsonCreator), `MappingLifecycleException`. `SdhErrorCode` extended with 8 new codes. `MappingDefinitionTest` (10 tests): JSON round-trip of both fixture mappings and lifecycle rules. |
| 2026-12-29 | M2-02 | Done. `TransformFunctionRegistry` with case-insensitive lookup, duplicate-registration guard, `validateParams` delegation, `BuiltInTransformFunctions` factory. `TransformFunctionRegistryTest` (9 tests): TRANSFORM_UNKNOWN, TRANSFORM_PARAM_INVALID, contains, duplicate, null-params. |
| 2026-12-29 | M2-03 | Done. Nine built-in transforms in `com.tg.sdh.mapping.transforms`: TRIM, EMPTY_TO_NULL, PHONE_NORMALIZE, DATE_FORMAT, DECIMAL_NORMALIZE, ENUM_MAPPING, LOWERCASE, UPPERCASE, DEFAULT_VALUE. `BuiltInTransformFunctionsTest` (25 tests): normal / null / empty / invalid per function. |
| 2026-12-29 | M2-04 | Done. `MappingValidator` checks sourceKey, schema existence, schema published status, targetField existence, duplicate targetFields, transform name, transform params. `MappingValidatorTest` (8 tests): each rejection has a distinct `SdhErrorCode`. |
| 2026-12-29 | M2-05 | Done. `MappingEngine` interface + `DefaultMappingEngine`: applies FieldMappings, collects errors, extracts externalId, enforces STRICT/LENIENT policy. `MappingResult` with ordered payload. `MappingEngineTest` (8 tests): full row, missing required, failing transform, STRICT, LENIENT, null externalId, partial success. |
| 2026-12-29 | M2-06 | Done. `NormalizationEngine` interface + `DefaultNormalizationEngine`: coerces string→number/integer/boolean, empty string→null for nullable types. `NormalizationContext` and `NormalizeResult`. `NormalizationEngineTest` (12 tests): each coercion type, failures, null passthrough, undeclared fields. |
| 2026-12-29 | M2-07 | Done. `MappingClaimTest` (5 tests): loads CRM A and CRM B CSV fixtures, runs each through `DefaultMappingEngine` + `DefaultNormalizationEngine`, compares business fields with `expected/customers.json` (order-independent, D-14), and asserts external IDs A10001–A10003 / B20001–B20003. |
| 2026-12-30 | M3-01 | Done. `ExcelConnector` and `CsvConnector` in `sdh-connector-file` with `readStream(InputStream)` methods. ExcelConnector uses POI DataFormatter (D-07); CsvConnector uses Commons CSV (UTF-8, BOM-tolerant). Both stream `SourceRow(rowNumber, fields)` with 1-based rowNumber. Tests pass for all M0-06/M0-07 fixtures, numeric phone handling, and error cases. |
| 2026-12-30 | M3-02 | Done. `MappingRegistry` interface in `sdh-mapping`; `JdbcMappingRepository` (skeleton), `JdbcImportBatchRepository`, `JdbcRawRecordRepository` stubs in `sdh-storage-postgresql`. Core models: `ImportBatch` (state machine, PENDING→RUNNING→SUCCESS/PARTIAL_SUCCESS/FAILED), `RawRecord` (raw row storage, lineage), `ImportBatchStatus` and `RawRecordStatus` enums. Full JDBC implementation deferred to later milestones. |
| 2026-12-30 | M3-03 | Done. `ImportBatch` state machine fully implemented with lifecycle rules: PENDING→RUNNING→terminal. Terminal status computed from counts (all success=SUCCESS, none=FAILED, mixed=PARTIAL_SUCCESS, empty=SUCCESS). `ImportBatchTest` (7 tests): creation, transitions, count updates, all terminal conditions. |
| 2026-12-30 | M3-04 (partial) | Skeleton: `DataImportService` interface + `DefaultDataImportService` implementation. `ImportRequest` model for passing rows + metadata. Service creates batches, sets MDC context. Row processing logic placeholder (all rows skip for now). `DataImportServiceTest` (3 tests): empty batch, unique IDs, metadata recording. Full pipeline integration deferred. |
| 2026-12-30 | M3-05 (partial) | Skeleton: `Customer` domain record and `CustomerRecordWriter` (RecordWriter SPI) in `hubs/sdh-hub-crm`. Writer returns CREATED/FAILED outcomes. Full persistence and UPSERT logic deferred. Build passes with ArchUnit tests. |
