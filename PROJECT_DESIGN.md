# Structured Data Hub（SDH）
## 项目总体设计文档

| 项目属性 | 内容 |
|---|---|
| 项目名称 | Structured Data Hub |
| 项目简称 | SDH |
| 项目定位 | 面向 AI 应用和企业系统的结构化数据接入、标准化、治理与交换基础设施 |
| 项目类型 | 开源 Java 基础设施项目 |
| 首选语言 | Java 21 |
| 核心框架 | Spring Boot 3.x |
| 数据库 | PostgreSQL |
| 扩展字段存储 | JSONB |
| Schema 标准 | JSON Schema Draft 2020-12 + SDH 扩展 |
| 对外接口 | Java SDK + REST API |
| 首个业务 Demo | 多格式 CRM Excel → 标准 Customer |
| 架构模式 | 模块化单体 + SPI 扩展 |
| 文档版本 | v1.0 |
| 状态 | 初始设计基线 |

---

# 1. 项目概述

## 1.1 项目背景

企业内部存在大量结构化数据，但不同系统之间的数据结构往往并不统一。

例如，不同 CRM 系统中的客户数据可能存在以下差异：

**CRM 系统 A**

| 字段 | 示例 |
|---|---|
| customer_name | 张三 |
| customer_type | ENTERPRISE |
| mobile | 13800000001 |
| sales_name | 李四 |
| customer_level | A |

**CRM 系统 B**

| 字段 | 示例 |
|---|---|
| company | 张三科技有限公司 |
| contact_person | 张三 |
| phone_number | 13800000001 |
| account_manager | 李四 |
| grade | VIP |

即使两个系统描述的是相同业务对象，字段名称、字段类型、枚举值、日期格式和业务含义也可能不同。

如果每个 AI 应用、业务系统都单独实现数据转换，会产生：

- 重复的数据清洗逻辑。
- 重复的字段映射逻辑。
- 不同应用之间的数据标准不一致。
- 数据来源和转换过程难以追溯。
- 新增数据源时需要重复开发。
- AI 应用难以稳定消费企业结构化数据。

SDH 希望解决的就是这一类问题。

## 1.2 项目定位

Structured Data Hub 是一个独立的结构化数据基础设施。

它提供统一的数据接入、Schema 管理、字段映射、数据标准化、数据校验、数据存储和数据交换能力。

SDH 不负责定义所有企业业务，而是提供一套可扩展的基础设施，让不同业务 Hub 根据自身领域定义业务数据模型。

例如：

- CRM Hub：客户、联系人、商机、销售活动。
- ERP Hub：产品、订单、供应商、库存。
- HR Hub：员工、部门、岗位。
- Finance Hub：账户、交易、预算。

各 Hub 独立定义自己的领域模型，并使用 SDH 提供的通用能力。

## 1.3 核心设计目标

1. **统一数据标准**：不同来源的数据能够转换为统一的领域数据结构。
2. **配置驱动转换**：字段映射通过 Mapping Definition 定义，而不是针对每个数据源编写专用代码。
3. **Schema 驱动校验**：通过 JSON Schema 定义数据结构和约束。
4. **数据可追溯**：保留来源信息、原始数据、Schema 版本和 Mapping 版本。
5. **可扩展**：支持未来增加 CRM、ERP、HR 等业务 Hub。
6. **可嵌入**：既能通过 Java SDK 集成，也能作为独立 REST 服务运行。
7. **测试优先**：提供标准测试数据、标准转换案例和完整端到端测试。

## 1.4 非目标

第一阶段不做以下事情：

- 不做通用数据仓库。
- 不做跨 Hub 的统一 JOIN 引擎。
- 不做完整 ETL 调度平台。
- 不做通用 BI 和报表系统。
- 不做复杂的数据血缘可视化平台。
- 不实现任意用户脚本执行。
- 不从零开发复杂的 Excel、PDF、Word 文档解析引擎。
- 不实现完整的企业身份认证和权限中心。
- 不把所有业务数据存放到一张通用 JSONB 表中。

这些功能可以在未来根据实际用户需求逐步扩展。

---

# 2. 总体架构

## 2.1 架构原则

采用：

**Core + Independent Hubs + Application Composition**

即：

- SDH Core 提供公共数据基础设施。
- 每个 Hub 独立管理自己的业务模型和数据。
- 上层应用根据业务需要组合多个 Hub 的数据。

Hub 之间不直接依赖，也不由 Core 负责跨 Hub 数据关联。

## 2.2 总体架构图

```mermaid
flowchart TB
    APP[上层业务应用 / AI 应用]

    subgraph HUBS[独立业务 Hub]
        CRM[CRM Hub]
        ERP[ERP Hub]
        HR[HR Hub]
    end

    subgraph SDH[Structured Data Hub Core]
        CORE[Universal Record / Common Model]
        SCHEMA[Schema Registry]
        MAPPING[Mapping Engine]
        NORMAL[Normalization Engine]
        VALIDATION[Validation Engine]
        GOVERNANCE[Governance / Audit]
        STORAGE[Storage SPI]
        IMPORT[Data Import Pipeline]
    end

    subgraph DATA[持久化层]
        META[(SDH Metadata)]
        CRMDB[(CRM Business Data)]
        ERPDB[(ERP Business Data)]
        HRDB[(HR Business Data)]
        RAW[(Raw Data)]
    end

    APP --> CRM
    APP --> ERP
    APP --> HR

    CRM --> CORE
    ERP --> CORE
    HR --> CORE

    CORE --> SCHEMA
    CORE --> MAPPING
    CORE --> NORMAL
    CORE --> VALIDATION
    CORE --> GOVERNANCE
    CORE --> STORAGE
    CORE --> IMPORT

    SCHEMA --> META
    MAPPING --> META
    IMPORT --> RAW

    CRM --> CRMDB
    ERP --> ERPDB
    HR --> HRDB
```

## 2.3 依赖规则

必须遵守以下依赖关系：

| 模块 | 可以依赖 | 禁止依赖 |
|---|---|---|
| SDH Core | JDK、公共基础库 | CRM、ERP、HR |
| SDH Schema | SDH Core | 具体业务 Hub |
| SDH Mapping | SDH Core | 具体业务 Hub |
| SDH Validation | SDH Core、Schema | 具体业务 Hub |
| SDH Storage SPI | SDH Core | 具体业务 Hub |
| CRM Hub | SDH SDK | ERP Hub、HR Hub |
| ERP Hub | SDH SDK | CRM Hub、HR Hub |
| 上层应用 | 多个 Hub | 无强制限制 |

Hub 之间不共享 Repository，也不共享业务数据库表。

如果上层应用需要客户与订单关联，应由上层应用调用 CRM Hub 和 ERP Hub，再自行组合。

## 2.4 部署模式

第一阶段采用模块化单体。

推荐部署方式：

```text
structured-data-hub
    |
    +-- Spring Boot Application
    |
    +-- SDH Core
    +-- SDH Schema
    +-- SDH Mapping
    +-- SDH Validation
    +-- SDH Normalization
    +-- SDH PostgreSQL Storage
    +-- CRM Hub
    |
    +-- PostgreSQL
```

Docker Compose 提供一键部署能力。

暂不拆分微服务，避免早期引入：

- 分布式事务。
- 服务发现。
- 远程调用。
- 消息一致性。
- 多服务部署和维护成本。

未来确实出现独立扩缩容、异步吞吐或团队边界需求时，再考虑拆分。

---

# 3. 核心领域模型

## 3.1 UniversalRecord

UniversalRecord 是 SDH 内部通用的数据交换模型。

它的作用是统一不同数据处理模块之间的数据传递方式，而不是要求所有 Hub 使用相同的物理存储结构。

```java
public class UniversalRecord {

    private String id;

    private String tenantId;

    private String hubType;

    private String entityType;

    private String schemaId;

    private String schemaVersion;

    private SourceInfo source;

    private SecurityInfo security;

    private LineageInfo lineage;

    private Map<String, Object> payload;

    private Map<String, Object> attributes;

    private Long version;

    private Instant createdAt;

    private Instant updatedAt;
}
```

字段说明：

| 字段 | 说明 |
|---|---|
| id | SDH 内部记录 ID |
| tenantId | 租户 ID |
| hubType | Hub 类型，例如 CRM |
| entityType | 实体类型，例如 customer |
| schemaId | Schema 标识 |
| schemaVersion | Schema 版本 |
| source | 数据来源信息 |
| security | 数据安全标签 |
| lineage | 数据转换追踪信息 |
| payload | 标准化后的业务数据 |
| attributes | 通用扩展属性 |
| version | 数据版本 |
| createdAt | 创建时间 |
| updatedAt | 更新时间 |

注意：

UniversalRecord 是通用交换对象。

实际写入业务数据库时，由对应 Hub 的 RecordWriter 将其转换成具体领域对象。

例如：

```text
UniversalRecord
       |
       v
CRM CustomerRecordWriter
       |
       v
Customer
       |
       v
crm.customer
```

## 3.2 SourceInfo

记录数据来源。

```java
public class SourceInfo {

    private String connectorType;

    private String connectorId;

    private String sourceSystem;

    private String externalId;

    private Instant sourceCreatedAt;

    private Instant sourceUpdatedAt;
}
```

示例：

```json
{
  "connectorType": "EXCEL",
  "connectorId": "crm_excel_a",
  "sourceSystem": "CRM_A",
  "externalId": "A10001"
}
```

## 3.3 SecurityInfo

记录数据安全标签。

```java
public class SecurityInfo {

    private String classification;

    private String ownerId;

    private String departmentId;

    private List<String> allowedUsers;

    private List<String> allowedDepartments;

    private List<String> allowedRoles;
}
```

安全级别建议：

- PUBLIC
- INTERNAL
- CONFIDENTIAL
- RESTRICTED

SecurityInfo 是安全元数据，不是完整的授权引擎。

实际权限判定由上层认证体系和 ACL Provider 完成。

## 3.4 LineageInfo

记录数据转换过程。

```java
public class LineageInfo {

    private String batchId;

    private String rawRecordId;

    private String mappingVersion;

    private String transformVersion;
}
```

通过这些字段可以回答：

- 这条客户数据来自哪个系统？
- 来自哪个导入批次？
- 原始 Excel 中对应哪一行？
- 使用了哪个 Mapping 版本？
- 使用了哪个数据转换规则版本？

---

# 4. Schema 管理

## 4.1 设计目标

Schema 用于定义业务数据结构。

采用：

**JSON Schema Draft 2020-12 + SDH 自定义扩展字段。**

不重新发明 Schema 描述语言。

SDH 负责：

- Schema 注册。
- Schema 版本管理。
- Schema 发布。
- Schema 查询。
- Schema 校验。
- Schema 扩展元数据管理。

## 4.2 SchemaDefinition

```java
public class SchemaDefinition {

    private String id;

    private String tenantId;

    private String hubType;

    private String schemaId;

    private String name;

    private String version;

    private String status;

    private JsonNode definition;

    private Instant createdAt;

    private Instant publishedAt;
}
```

示例：

```json
{
  "schemaId": "crm.customer",
  "hubType": "CRM",
  "version": "1.0.0",
  "type": "object",
  "required": [
    "name",
    "phone"
  ],
  "properties": {
    "name": {
      "type": "string",
      "minLength": 1,
      "description": "客户名称",
      "x-sdh-searchable": true
    },
    "phone": {
      "type": "string",
      "description": "客户联系电话",
      "x-sdh-sensitive": true
    },
    "industry": {
      "type": "string",
      "description": "所属行业"
    },
    "customerLevel": {
      "type": "string",
      "enum": [
        "A",
        "B",
        "C"
      ]
    }
  },
  "additionalProperties": false
}
```

## 4.3 SDH 扩展字段

建议支持以下扩展属性：

| 扩展属性 | 说明 |
|---|---|
| x-sdh-sensitive | 是否敏感数据 |
| x-sdh-searchable | 是否允许搜索 |
| x-sdh-indexed | 是否建议建立索引 |
| x-sdh-display-name | 展示名称 |
| x-sdh-classification | 数据安全级别 |
| x-sdh-default-value | 默认值 |
| x-sdh-unique | 是否业务唯一 |

扩展属性不应破坏 JSON Schema 原有语义。

## 4.4 Schema 版本管理

采用不可变版本策略。

例如：

```text
crm.customer
    |
    +-- 1.0.0
    +-- 1.1.0
    +-- 2.0.0
```

规则：

1. DRAFT 状态允许修改。
2. PUBLISHED 状态不可原地修改。
3. 发布新版本必须使用新的版本号。
4. Mapping Definition 必须明确引用 Schema 版本。
5. 已导入数据需要保留当时使用的 Schema 版本。
6. Schema 版本升级不自动修改历史业务数据。

第一版使用明确支持的 JSON Schema 子集，并固定校验器版本。对未支持的关键字应明确报错，不应静默忽略。

---

# 5. Mapping Definition

## 5.1 设计目标

Mapping Engine 是 SDH 最核心的能力之一。

它解决不同数据源字段结构不同的问题。

原则：

**同一个目标 Schema，可以对应多套 Mapping Definition。**

例如：

```text
CRM Excel A ---- Mapping A ----+
                               |
                               +---- crm.customer 1.0.0
                               |
CRM Excel B ---- Mapping B ----+
```

不应该为每一种 CRM 数据源编写一套专用 Java 转换代码。

## 5.2 MappingDefinition

```java
public class MappingDefinition {

    private String id;

    private String tenantId;

    private String mappingId;

    private String name;

    private String sourceType;

    private String targetHubType;

    private String targetEntityType;

    private String schemaId;

    private String schemaVersion;

    private String version;

    private String status;

    private List<FieldMapping> mappings;
}
```

字段映射：

```java
public class FieldMapping {

    private String sourceField;

    private String targetField;

    private boolean required;

    private String transform;

    private Map<String, Object> parameters;
}
```

## 5.3 Mapping Definition 示例

CRM A：

```json
{
  "mappingId": "crm_a_customer_mapping",
  "sourceType": "EXCEL",
  "targetHubType": "CRM",
  "targetEntityType": "customer",
  "schemaId": "crm.customer",
  "schemaVersion": "1.0.0",
  "version": "1.0.0",
  "mappings": [
    {
      "sourceField": "customer_name",
      "targetField": "name",
      "required": true,
      "transform": "TRIM"
    },
    {
      "sourceField": "mobile",
      "targetField": "phone",
      "required": true,
      "transform": "PHONE_NORMALIZE"
    },
    {
      "sourceField": "customer_type",
      "targetField": "industry",
      "required": false,
      "transform": "ENUM_MAPPING",
      "parameters": {
        "mapping": {
          "ENTERPRISE": "企业",
          "PERSONAL": "个人"
        }
      }
    },
    {
      "sourceField": "customer_level",
      "targetField": "customerLevel",
      "required": false,
      "transform": "TRIM"
    },
    {
      "sourceField": "sales_name",
      "targetField": "ownerName",
      "required": false,
      "transform": "TRIM"
    }
  ]
}
```

CRM B：

```json
{
  "mappingId": "crm_b_customer_mapping",
  "sourceType": "EXCEL",
  "targetHubType": "CRM",
  "targetEntityType": "customer",
  "schemaId": "crm.customer",
  "schemaVersion": "1.0.0",
  "version": "1.0.0",
  "mappings": [
    {
      "sourceField": "company",
      "targetField": "name",
      "required": true,
      "transform": "TRIM"
    },
    {
      "sourceField": "phone_number",
      "targetField": "phone",
      "required": true,
      "transform": "PHONE_NORMALIZE"
    },
    {
      "sourceField": "business_type",
      "targetField": "industry",
      "required": false,
      "transform": "ENUM_MAPPING",
      "parameters": {
        "mapping": {
          "CORPORATE": "企业",
          "INDIVIDUAL": "个人"
        }
      }
    },
    {
      "sourceField": "grade",
      "targetField": "customerLevel",
      "required": false,
      "transform": "ENUM_MAPPING",
      "parameters": {
        "mapping": {
          "VIP": "A",
          "NORMAL": "B",
          "LOW": "C"
        }
      }
    },
    {
      "sourceField": "account_manager",
      "targetField": "ownerName",
      "required": false,
      "transform": "TRIM"
    }
  ]
}
```

## 5.4 TransformFunction

第一版采用白名单转换函数。

```java
public interface TransformFunction {

    String name();

    Object execute(
        Object input,
        Map<String, Object> parameters
    );
}
```

第一版内置函数：

| 函数 | 说明 |
|---|---|
| TRIM | 字符串去空格 |
| EMPTY_TO_NULL | 空字符串转 null |
| PHONE_NORMALIZE | 手机号格式标准化 |
| DATE_FORMAT | 日期格式转换 |
| DECIMAL_NORMALIZE | 数值格式转换 |
| ENUM_MAPPING | 枚举值映射 |
| LOWERCASE | 转小写 |
| UPPERCASE | 转大写 |
| DEFAULT_VALUE | 设置默认值 |

安全规则：

禁止直接执行 Mapping JSON 中提供的 JavaScript、Groovy、Java 代码。

所有转换函数必须经过注册、白名单校验和参数验证。

## 5.5 Mapping 版本管理

Mapping Definition 同样采用版本管理。

```text
crm_a_customer_mapping
    |
    +-- 1.0.0
    +-- 1.1.0
```

发布后的 Mapping Definition 不允许原地修改。

修改字段规则时发布新版本。

每次导入必须记录实际使用的 Mapping 版本。

---

# 6. 数据导入 Pipeline

## 6.1 总体流程

```mermaid
flowchart TD
    A[数据源文件]
    B[Connector 读取]
    C[Raw Data Storage]
    D[Field Mapping]
    E[Normalization]
    F[JSON Schema Validation]
    G[Domain Validation]
    H{校验通过?}
    I[RecordWriter]
    J[业务 Hub 存储]
    K[记录校验错误]
    L[Import Batch 汇总]

    A --> B
    B --> C
    C --> D
    D --> E
    E --> F
    F --> G
    G --> H
    H -->|是| I
    I --> J
    H -->|否| K
    J --> L
    K --> L
```

## 6.2 Pipeline 阶段

### 阶段一：数据读取

由 Connector 负责。

第一版实现：

- Excel Connector。
- CSV Connector。

Excel 解析建议使用成熟的 Apache POI。

不要在第一版自己开发 Excel 文件解析引擎。

### 阶段二：原始数据保存

原始数据保存到 Raw Data Storage。

目的：

- 支持问题排查。
- 支持重新执行 Mapping。
- 支持 Schema 升级后重新处理。
- 支持数据审计。

原始数据必须受到租户隔离和访问控制保护，并设置可配置的保留期限。

### 阶段三：字段映射

读取 Mapping Definition，将来源字段映射到目标字段。

### 阶段四：数据标准化

执行白名单 TransformFunction。

### 阶段五：数据校验

执行两类校验：

1. JSON Schema 校验。
2. Hub 领域校验。

例如：

- 客户名称不能为空。
- 手机号格式合法。
- 客户等级必须在允许范围内。

### 阶段六：业务写入

通过 RecordWriter SPI 写入具体 Hub。

```java
public interface RecordWriter {

    String getHubType();

    String getEntityType();

    WriteResult write(UniversalRecord record);
}
```

CRM Hub 实现：

```java
@Component
public class CustomerRecordWriter
        implements RecordWriter {

    @Override
    public String getHubType() {
        return "CRM";
    }

    @Override
    public String getEntityType() {
        return "customer";
    }

    @Override
    public WriteResult write(UniversalRecord record) {
        // 转换为 Customer 领域对象
        // 执行幂等判断
        // 写入 CRM 数据库
        return WriteResult.success();
    }
}
```

## 6.3 Import Batch

每次导入创建一个批次。

状态：

- PENDING
- RUNNING
- SUCCESS
- PARTIAL_SUCCESS
- FAILED
- CANCELLED

批次记录：

- 总记录数。
- 成功数量。
- 失败数量。
- 跳过数量。
- 开始时间。
- 结束时间。
- 使用的 Mapping 版本。
- 使用的 Schema 版本。

第一版按单条记录独立处理，避免大批量导入使用一个超长事务。

批次统计需要具备幂等性，失败记录支持重试。

## 6.4 幂等设计

建议来源唯一键：

```text
tenant_id
+ connector_id
+ entity_type
+ external_id
```

注意：

- 外部 ID 不存在时，需要明确配置其他幂等策略。
- 重复导入不能产生重复业务记录。
- 新数据覆盖旧数据还是忽略，需要由 Hub 的写入策略决定。
- 第一版至少支持 UPSERT 和 IGNORE 两种策略。

---

# 7. 数据库设计

## 7.1 数据库选型

使用 PostgreSQL。

原因：

- 原生 JSONB。
- 支持 GIN 索引。
- 支持事务。
- 支持复杂索引。
- 适合结构化字段与动态扩展字段共存。

## 7.2 Schema 分区

建议：

```text
PostgreSQL
    |
    +-- sdh
    |    |
    |    +-- schema_definition
    |    +-- connector
    |    +-- mapping_definition
    |    +-- import_batch
    |    +-- raw_record
    |    +-- validation_error
    |
    +-- crm
    |    |
    |    +-- customer
    |    +-- contact
    |    +-- opportunity
    |
    +-- erp
    |
    +-- hr
```

SDH 只管理公共元数据。

业务 Hub 自己管理业务表。

## 7.3 Schema Definition 表

```sql
CREATE TABLE sdh.schema_definition (
    id              UUID PRIMARY KEY,
    tenant_id       VARCHAR(64),
    hub_type        VARCHAR(64) NOT NULL,
    schema_id       VARCHAR(128) NOT NULL,
    name            VARCHAR(128) NOT NULL,
    version         VARCHAR(32) NOT NULL,
    status          VARCHAR(32) NOT NULL,
    definition      JSONB NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    published_at    TIMESTAMPTZ
);

CREATE UNIQUE INDEX uk_schema_tenant_version
ON sdh.schema_definition (
    tenant_id,
    hub_type,
    schema_id,
    version
)
WHERE tenant_id IS NOT NULL;

CREATE UNIQUE INDEX uk_schema_global_version
ON sdh.schema_definition (
    hub_type,
    schema_id,
    version
)
WHERE tenant_id IS NULL;
```

## 7.4 Connector 表

```sql
CREATE TABLE sdh.connector (
    id              UUID PRIMARY KEY,
    tenant_id       VARCHAR(64) NOT NULL,
    connector_id    VARCHAR(128) NOT NULL,
    name            VARCHAR(128) NOT NULL,
    connector_type  VARCHAR(32) NOT NULL,
    config          JSONB,
    credential_ref  VARCHAR(256),
    status          VARCHAR(32) NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    UNIQUE (tenant_id, connector_id)
);
```

凭证不能明文保存到 config。

应使用加密存储或凭证引用。

## 7.5 Mapping Definition 表

```sql
CREATE TABLE sdh.mapping_definition (
    id                  UUID PRIMARY KEY,
    tenant_id           VARCHAR(64),
    mapping_id          VARCHAR(128) NOT NULL,
    name                VARCHAR(128) NOT NULL,
    source_type         VARCHAR(32) NOT NULL,
    target_hub_type     VARCHAR(64) NOT NULL,
    target_entity_type  VARCHAR(128) NOT NULL,
    schema_id           VARCHAR(128) NOT NULL,
    schema_version      VARCHAR(32) NOT NULL,
    version             VARCHAR(32) NOT NULL,
    status              VARCHAR(32) NOT NULL,
    definition          JSONB NOT NULL,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    published_at        TIMESTAMPTZ
);
```

生产 DDL 还应补充租户/全局 Mapping 的唯一索引、版本索引和外键约束。

## 7.6 Import Batch 表

```sql
CREATE TABLE sdh.import_batch (
    id                  UUID PRIMARY KEY,
    tenant_id           VARCHAR(64) NOT NULL,
    batch_id            VARCHAR(128) NOT NULL,
    connector_id        VARCHAR(128),
    mapping_id          VARCHAR(128) NOT NULL,
    mapping_version     VARCHAR(32) NOT NULL,
    schema_id           VARCHAR(128) NOT NULL,
    schema_version      VARCHAR(32) NOT NULL,
    status              VARCHAR(32) NOT NULL,
    total_count         INTEGER NOT NULL DEFAULT 0,
    success_count       INTEGER NOT NULL DEFAULT 0,
    failed_count        INTEGER NOT NULL DEFAULT 0,
    skipped_count       INTEGER NOT NULL DEFAULT 0,
    started_at          TIMESTAMPTZ,
    finished_at         TIMESTAMPTZ,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    UNIQUE (tenant_id, batch_id)
);
```

## 7.7 Raw Record 表

```sql
CREATE TABLE sdh.raw_record (
    id              UUID PRIMARY KEY,
    tenant_id       VARCHAR(64) NOT NULL,
    batch_id        VARCHAR(128) NOT NULL,
    connector_id    VARCHAR(128),
    entity_type     VARCHAR(128) NOT NULL,
    external_id     VARCHAR(256),
    row_number      INTEGER,
    raw_payload     JSONB NOT NULL,
    process_status  VARCHAR(32) NOT NULL,
    processed_at    TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
```

## 7.8 Validation Error 表

```sql
CREATE TABLE sdh.validation_error (
    id              UUID PRIMARY KEY,
    tenant_id       VARCHAR(64) NOT NULL,
    batch_id        VARCHAR(128) NOT NULL,
    raw_record_id   UUID,
    entity_type     VARCHAR(128),
    field_path      VARCHAR(512),
    error_code      VARCHAR(128) NOT NULL,
    message         TEXT,
    severity        VARCHAR(32) NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
```

## 7.9 CRM Customer 表

第一版标准 Customer 模型：

```sql
CREATE TABLE crm.customer (
    id                  UUID PRIMARY KEY,
    tenant_id           VARCHAR(64) NOT NULL,

    name                VARCHAR(256) NOT NULL,
    phone               VARCHAR(64),
    industry            VARCHAR(128),
    customer_level      VARCHAR(32),
    owner_id            VARCHAR(128),
    owner_name          VARCHAR(128),
    department_id       VARCHAR(128),

    classification      VARCHAR(32) NOT NULL DEFAULT 'INTERNAL',

    source_system       VARCHAR(128),
    external_id         VARCHAR(256),

    attributes          JSONB NOT NULL DEFAULT '{}'::jsonb,

    schema_version      VARCHAR(32) NOT NULL,
    version             BIGINT NOT NULL DEFAULT 1,

    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uk_customer_source
ON crm.customer (
    tenant_id,
    source_system,
    external_id
)
WHERE source_system IS NOT NULL
  AND external_id IS NOT NULL;

CREATE INDEX idx_customer_tenant_name
ON crm.customer (tenant_id, name);

CREATE INDEX idx_customer_tenant_owner
ON crm.customer (tenant_id, owner_id);

CREATE INDEX idx_customer_attributes
ON crm.customer USING GIN (attributes);
```

业务表中的核心字段必须具有明确语义和数据类型。

attributes 仅用于业务扩展，不应把核心字段全部塞进 JSONB。

---

# 8. Java API 设计

## 8.1 SchemaRegistry

```java
public interface SchemaRegistry {

    SchemaDefinition getSchema(
        String tenantId,
        String hubType,
        String schemaId,
        String version
    );

    void registerSchema(SchemaDefinition definition);

    void publishSchema(
        String tenantId,
        String hubType,
        String schemaId,
        String version
    );

    List<SchemaDefinition> listSchemas(
        String tenantId,
        String hubType
    );
}
```

## 8.2 MappingEngine

```java
public interface MappingEngine {

    Map<String, Object> map(
        Map<String, Object> source,
        MappingDefinition definition
    );
}
```

## 8.3 NormalizationEngine

```java
public interface NormalizationEngine {

    NormalizeResult normalize(
        Map<String, Object> input,
        NormalizationContext context
    );
}
```

## 8.4 ValidationEngine

```java
public interface ValidationEngine {

    ValidationResult validate(
        Map<String, Object> data,
        ValidationContext context
    );
}
```

## 8.5 DataImportService

```java
public interface DataImportService {

    ImportResult importData(ImportRequest request);
}
```

## 8.6 HubRecordConverter

```java
public interface HubRecordConverter<T> {

    String getHubType();

    String getEntityType();

    T convert(UniversalRecord record);
}
```

Hub 自己负责将通用数据对象转换成领域对象。

## 8.7 Storage SPI

存储接口应保持简单：

```java
public interface RecordWriter {

    String getHubType();

    String getEntityType();

    WriteResult write(UniversalRecord record);
}
```

不同 Hub 可以实现自己的 RecordWriter。

SDH Core 不直接引用 CRM Repository。

---

# 9. REST API 设计

REST API 与 Java SDK 必须复用相同的 Service 层。

## 9.1 Schema API

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | /api/v1/schemas | 注册 Schema |
| GET | /api/v1/schemas | 查询 Schema 列表 |
| GET | /api/v1/schemas/{schemaId} | 查询 Schema |
| POST | /api/v1/schemas/{schemaId}/publish | 发布 Schema |

## 9.2 Mapping API

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | /api/v1/mappings | 注册 Mapping |
| GET | /api/v1/mappings | 查询 Mapping |
| GET | /api/v1/mappings/{mappingId} | 获取 Mapping |
| POST | /api/v1/mappings/{mappingId}/publish | 发布 Mapping |

## 9.3 Import API

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | /api/v1/data/import | 创建导入任务 |
| GET | /api/v1/batches/{batchId} | 查询批次 |
| GET | /api/v1/batches/{batchId}/errors | 查询错误 |
| POST | /api/v1/batches/{batchId}/retry | 重试失败记录 |

## 9.4 Validation API

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | /api/v1/data/validate | 校验数据 |
| POST | /api/v1/data/preview-mapping | 预览映射结果 |

所有接口必须执行租户隔离。

tenantId 从认证上下文获取，不能信任客户端在请求体中自行传入的值。

---

# 10. Maven 项目结构

建议采用多模块 Maven 工程。

```text
structured-data-hub/
│
├── pom.xml
│
├── sdh-core/
│   └── 通用领域对象、公共异常、公共接口
│
├── sdh-schema/
│   └── SchemaDefinition、SchemaRegistry、JSON Schema 校验
│
├── sdh-mapping/
│   └── MappingDefinition、MappingEngine、TransformFunction
│
├── sdh-normalization/
│   └── 数据标准化
│
├── sdh-validation/
│   └── 通用校验、领域校验
│
├── sdh-governance/
│   └── 安全标签、审计、数据治理
│
├── sdh-storage-spi/
│   └── RecordWriter、Repository SPI
│
├── sdh-storage-postgresql/
│   └── PostgreSQL 实现
│
├── sdh-import/
│   └── DataImportService、Pipeline、Batch
│
├── sdh-connector-spi/
│   └── Connector 接口
│
├── sdh-connector-excel/
│   └── Excel Connector
│
├── sdh-connector-csv/
│   └── CSV Connector
│
├── sdh-spring-boot-starter/
│   └── 自动配置、Java SDK 入口
│
├── sdh-rest-server/
│   └── REST Controller、异常处理、认证适配
│
├── sdh-test-support/
│   └── 标准测试数据、测试工具、Fixture
│
├── sdh-examples/
│   └── 完整 Demo
│
├── sdh-integration-tests/
│   └── 端到端测试
│
├── testdata/
│   ├── crm-a/
│   ├── crm-b/
│   ├── mappings/
│   ├── expected/
│   └── schemas/
│
├── docs/
│   ├── PROJECT_DESIGN.md
│   ├── ARCHITECTURE.md
│   ├── DATA_MODEL.md
│   ├── API.md
│   ├── TESTING.md
│   └── CONTRIBUTING.md
│
└── docker-compose.yml
```

模块依赖必须遵守前文的分层规则。

不建议为了追求模块数量而拆分过细。若某个模块第一版尚无独立扩展价值，可以暂时合并实现，但应保持清晰的包和依赖边界。

---

# 11. 标准测试数据体系

## 11.1 测试优先原则

测试数据必须与项目代码一起维护。

项目从第一天开始就应包含：

1. 标准 Customer Schema。
2. CRM A 测试 Excel。
3. CRM B 测试 Excel。
4. CRM A Mapping Definition。
5. CRM B Mapping Definition。
6. 标准 Customer 预期结果。
7. 非法数据测试文件。
8. 重复导入测试数据。
9. 自动化端到端测试。

不能等核心功能完成后再补测试数据。

## 11.2 测试数据目录

```text
testdata/
│
├── crm-a/
│   ├── customers.xlsx
│   └── customers-invalid.xlsx
│
├── crm-b/
│   ├── customers.xlsx
│   └── customers-invalid.xlsx
│
├── mappings/
│   ├── crm-a-customer-v1.json
│   └── crm-b-customer-v1.json
│
├── schemas/
│   └── crm-customer-v1.json
│
├── expected/
│   ├── customers.json
│   ├── crm-a-result.json
│   └── crm-b-result.json
│
└── README.md
```

## 11.3 CRM A Excel 测试数据

文件：`testdata/crm-a/customers.xlsx`

Sheet：Customers

| customer_id | customer_name | mobile | customer_type | customer_level | sales_name |
|---|---|---|---|---|---|
| A10001 | 张三科技有限公司 | 13800000001 | ENTERPRISE | A | 李四 |
| A10002 | 王五商贸有限公司 | 13800000002 | ENTERPRISE | B | 赵六 |
| A10003 | 陈七 | 13800000003 | PERSONAL | C | 李四 |

特点：

- 字段使用下划线命名。
- 使用 customer_name 表示客户名称。
- 使用 mobile 表示手机号。
- 使用 ENTERPRISE/PERSONAL 表示客户类型。

## 11.4 CRM B Excel 测试数据

文件：`testdata/crm-b/customers.xlsx`

Sheet：AccountList

| account_no | company | phone_number | business_type | grade | account_manager |
|---|---|---|---|---|---|
| B20001 | 张三科技有限公司 | 13800000001 | CORPORATE | VIP | 李四 |
| B20002 | 王五商贸有限公司 | 13800000002 | CORPORATE | NORMAL | 赵六 |
| B20003 | 陈七 | 13800000003 | INDIVIDUAL | LOW | 李四 |

特点：

- 字段命名与 CRM A 完全不同。
- 使用 company 表示客户名称。
- 使用 phone_number 表示手机号。
- 使用 CORPORATE/INDIVIDUAL 表示客户类型。
- 使用 VIP/NORMAL/LOW 表示客户等级。

## 11.5 标准 Customer Schema

文件：`testdata/schemas/crm-customer-v1.json`

```json
{
  "$schema": "https://json-schema.org/draft/2020-12/schema",
  "$id": "crm.customer",
  "title": "CRM Customer",
  "type": "object",
  "required": [
    "name",
    "phone"
  ],
  "properties": {
    "name": {
      "type": "string",
      "minLength": 1
    },
    "phone": {
      "type": "string"
    },
    "industry": {
      "type": ["string", "null"]
    },
    "customerLevel": {
      "type": ["string", "null"],
      "enum": ["A", "B", "C", null]
    },
    "ownerName": {
      "type": ["string", "null"]
    }
  },
  "additionalProperties": false
}
```

## 11.6 统一预期结果

文件：`testdata/expected/customers.json`

```json
[
  {
    "name": "张三科技有限公司",
    "phone": "13800000001",
    "industry": "企业",
    "customerLevel": "A",
    "ownerName": "李四"
  },
  {
    "name": "王五商贸有限公司",
    "phone": "13800000002",
    "industry": "企业",
    "customerLevel": "B",
    "ownerName": "赵六"
  },
  {
    "name": "陈七",
    "phone": "13800000003",
    "industry": "个人",
    "customerLevel": "C",
    "ownerName": "李四"
  }
]
```

CRM A 和 CRM B 分别导入后，标准业务字段必须得到相同的预期结果。

需要注意：

来源系统、外部 ID、导入批次等追踪字段允许不同。

比较时应区分：

- 标准 Customer 业务字段。
- 数据来源与血缘字段。
- 数据库生成的内部 ID 和时间字段。

不能因为来源系统不同，就把两条数据的来源信息也要求完全相同。

## 11.7 非法测试数据

必须包含以下场景：

| 测试场景 | 输入问题 | 预期结果 |
|---|---|---|
| 缺少客户名称 | name 为空 | 校验失败 |
| 手机号为空 | phone 为空 | 按 Schema 规则失败 |
| 客户等级非法 | grade = UNKNOWN | 校验失败 |
| 枚举值未配置 | business_type = OTHER | 映射失败或产生明确警告 |
| 日期格式错误 | 日期无法解析 | 标准化失败 |
| 必需来源字段不存在 | Excel 缺少 phone_number | Mapping 失败 |
| 重复导入 | 同一文件重复提交 | 不产生重复客户 |
| 空行 | Excel 中存在空行 | 按配置跳过 |
| 未知列 | Excel 存在额外列 | 按严格或宽松策略处理 |

每种错误都应包含：

- 原始行号。
- 字段路径。
- 错误编码。
- 错误描述。
- 批次 ID。
- 原始记录 ID。

---

# 12. 自动化测试体系

## 12.1 测试分层

```text
Unit Tests
    |
    +-- MappingEngineTest
    +-- TransformFunctionTest
    +-- SchemaValidatorTest
    +-- NormalizationEngineTest
    +-- ValidationEngineTest
    |
Integration Tests
    |
    +-- PostgreSQLStorageTest
    +-- SchemaRegistryIntegrationTest
    +-- ImportPipelineIntegrationTest
    |
End-to-End Tests
    |
    +-- CRM A Excel -> Customer
    +-- CRM B Excel -> Customer
    +-- Invalid Excel -> Validation Errors
    +-- Duplicate Import -> Idempotency
    |
API Tests
    |
    +-- Schema REST API
    +-- Mapping REST API
    +-- Import REST API
```

## 12.2 单元测试

重点测试：

- 字段映射正确性。
- TransformFunction 正确性。
- JSON Schema 校验。
- 字段缺失处理。
- 数据类型转换。
- 枚举转换。
- 异常处理。

单元测试不依赖真实 PostgreSQL。

## 12.3 集成测试

使用 Testcontainers 启动真实 PostgreSQL。

验证：

- Schema 注册和读取。
- Mapping 保存和读取。
- Raw Record 保存。
- Import Batch 状态更新。
- Customer 写入。
- JSONB 扩展字段读写。
- 唯一索引和幂等逻辑。

不应只用 H2 代替 PostgreSQL 来验证 JSONB 和 PostgreSQL 专有行为。

## 12.4 核心端到端测试

这是项目第一阶段最重要的测试。

测试名称：

`CrmExcelImportEndToEndTest`

执行流程：

```mermaid
flowchart TD
    A[启动 PostgreSQL Testcontainer]
    B[初始化 SDH Schema]
    C[注册 crm.customer Schema]
    D[注册 CRM A Mapping]
    E[注册 CRM B Mapping]
    F[导入 CRM A Excel]
    G[导入 CRM B Excel]
    H[读取 CRM Customer 数据]
    I[与标准 expected 数据比较]
    J[检查批次和血缘信息]
    K[测试通过]
    
    A --> B --> C --> D --> E --> F --> G --> H --> I --> J --> K
```

建议拆成以下独立测试：

### 测试一：CRM A 导入

输入：

`testdata/crm-a/customers.xlsx`

使用：

`crm-a-customer-v1.json`

预期：

- 成功读取 3 条数据。
- 成功映射 3 条数据。
- 成功校验 3 条数据。
- 成功写入 3 条 Customer。
- 业务字段与标准预期结果一致。

### 测试二：CRM B 导入

输入：

`testdata/crm-b/customers.xlsx`

使用：

`crm-b-customer-v1.json`

预期：

- 成功读取 3 条数据。
- 成功映射 3 条数据。
- 成功校验 3 条数据。
- 成功写入 3 条 Customer。
- 业务字段与标准预期结果一致。

### 测试三：不同来源结果一致性

分别读取 CRM A 和 CRM B 的标准 Customer 结果。

按照标准字段比较：

```java
assertThat(crmAResults)
    .usingRecursiveComparison()
    .isEqualTo(crmBResults);
```

实际测试中应排除来源信息、数据库生成 ID、创建时间等非标准业务字段。

### 测试四：错误数据处理

输入非法 Excel。

预期：

- 合法记录正常入库。
- 非法记录不写入业务表。
- 错误记录保存到 validation_error。
- 批次状态为 PARTIAL_SUCCESS 或 FAILED。
- 可以根据错误信息定位原始 Excel 行号和字段。

### 测试五：重复导入

重复导入同一份 Excel。

预期：

- 不产生重复 Customer。
- 不产生重复来源唯一键。
- 批次统计正确。
- 重复数据按照配置的写入策略处理。

### 测试六：版本可追溯

修改 Mapping 后发布新版本。

使用新版本重新导入。

预期：

- 历史批次仍然记录旧 Mapping 版本。
- 新批次记录新 Mapping 版本。
- 两次导入结果可以追溯和比较。

## 12.5 测试执行命令

建议提供统一测试入口：

```bash
# 执行全部单元测试
mvn test

# 执行集成测试
mvn verify -Pintegration-test

# 执行端到端 Demo 测试
mvn verify -Pe2e-test

# 执行全部测试
mvn clean verify
```

具体 Maven Profile 和插件配置在工程实现时统一定义。

CI 必须执行完整测试，不能只执行编译。

---

# 13. 数据安全和多租户

## 13.1 多租户隔离

所有租户业务数据必须包含 tenant_id。

数据库查询必须带租户条件。

不能仅依靠 Controller 层过滤。

建议在 Repository 和 Service 层统一注入租户上下文。

## 13.2 数据敏感级别

第一版支持：

- PUBLIC
- INTERNAL
- CONFIDENTIAL
- RESTRICTED

敏感字段可以通过 Schema 扩展元数据标记。

## 13.3 凭证安全

Connector 凭证不能明文保存。

使用：

- 加密存储。
- Secret Manager。
- Credential Reference。

## 13.4 数据保留

Raw Record 应提供可配置保留期限。

删除策略需要考虑：

- 原始数据。
- 业务数据。
- 校验错误。
- 导入批次。
- 数据审计。

敏感数据不能因为保留原始数据而无限期滞留。

---

# 14. 可观测性

第一版至少提供：

- 导入批次数。
- 成功记录数。
- 失败记录数。
- 单条记录处理耗时。
- 批次总耗时。
- Schema 校验失败次数。
- Mapping 失败次数。
- Connector 读取失败次数。

日志必须带有：

- tenantId。
- batchId。
- connectorId。
- mappingId。
- rawRecordId。

避免在普通日志中直接输出手机号等敏感字段。

---

# 15. 开发路线图

## Phase 0：项目骨架

目标：建立项目规范和测试基线。

交付：

- Maven 多模块结构。
- Spring Boot 启动工程。
- PostgreSQL Docker Compose。
- Flyway 数据库迁移。
- CI 测试流水线。
- 标准测试数据目录。
- 标准 Customer Schema。
- 两份 CRM Excel。
- 两套 Mapping JSON。
- 统一预期结果 JSON。

验收：

项目可以正常编译，数据库可以启动，测试数据可以被读取，CI 可以执行测试。

## Phase 1：核心模型

实现：

- UniversalRecord。
- SourceInfo。
- SecurityInfo。
- LineageInfo。
- SchemaDefinition。
- SchemaRegistry。

验收：

可以注册、查询、发布 Schema。

## Phase 2：Mapping Engine

实现：

- MappingDefinition。
- FieldMapping。
- MappingEngine。
- TransformFunction Registry。
- 内置转换函数。

验收：

CRM A 和 CRM B 的原始数据可以分别映射为统一 Customer 结构。

## Phase 3：Normalization & Validation

实现：

- NormalizationEngine。
- JSON Schema Validator。
- Domain Validator。
- ValidationResult。
- ValidationError。

验收：

非法数据能够准确报告错误字段和错误原因。

## Phase 4：Storage & Import Pipeline

实现：

- PostgreSQL Metadata Storage。
- Raw Record Storage。
- Import Batch。
- RecordWriter SPI。
- DataImportService。
- 幂等写入。

验收：

能够完成从 Excel 到 CRM Customer 数据库的完整导入。

## Phase 5：端到端测试

实现：

- CRM A Excel E2E。
- CRM B Excel E2E。
- 非法数据 E2E。
- 重复导入 E2E。
- Mapping 版本追溯 E2E。

验收：

两套不同结构的 Excel 导入后，标准业务字段得到相同结果，所有测试通过。

## Phase 6：SDK 和 REST API

实现：

- Spring Boot Starter。
- Java SDK。
- Schema REST API。
- Mapping REST API。
- Import REST API。
- 错误报告 API。

验收：

既可以在 Java 项目中嵌入使用，也可以通过 REST API 使用。

## Phase 7：开源 Demo 和文档

实现：

- README。
- 架构图。
- 快速启动文档。
- API 文档。
- 测试说明。
- Docker Compose。
- Demo 演示。

验收：

新用户可以在本地启动项目，并独立复现 CRM A、CRM B 的标准化导入过程。

---

# 16. 第一阶段 MVP 验收标准

| 编号 | 验收项 | 预期结果 |
|---|---|---|
| 1 | Schema 注册 | 成功 |
| 2 | Schema 发布 | 成功 |
| 3 | Mapping A 注册 | 成功 |
| 4 | Mapping B 注册 | 成功 |
| 5 | CRM A Excel 读取 | 成功 |
| 6 | CRM B Excel 读取 | 成功 |
| 7 | CRM A 字段映射 | 成功 |
| 8 | CRM B 字段映射 | 成功 |
| 9 | 数据标准化 | 成功 |
| 10 | JSON Schema 校验 | 成功 |
| 11 | 非法数据定位 | 成功 |
| 12 | Customer 写入 | 成功 |
| 13 | 重复导入幂等 | 成功 |
| 14 | 批次状态记录 | 成功 |
| 15 | 来源信息追溯 | 成功 |
| 16 | Mapping 版本追溯 | 成功 |
| 17 | Java SDK 调用 | 成功 |
| 18 | REST API 调用 | 成功 |
| 19 | 全部 E2E 测试 | 通过 |
| 20 | Docker Compose 部署 | 成功 |

核心验收标准：

**两份字段结构完全不同的 CRM Excel，经过两套不同 Mapping Definition，最终生成完全一致的标准 Customer 业务数据结构。**

这是 SDH 第一版最重要的产品证明。

---

# 17. 未来扩展方向

完成 MVP 后，再考虑以下能力。

## 17.1 更多 Connector

- MySQL Connector。
- PostgreSQL Connector。
- REST API Connector。
- CRM 系统 Connector。
- ERP Connector。
- CSV / Excel 扩展能力。

## 17.2 更多业务 Hub

- CRM Hub。
- ERP Hub。
- HR Hub。
- Finance Hub。
- Product Hub。

## 17.3 数据质量

- 数据完整性评分。
- 数据重复检测。
- 字段质量报告。
- 数据异常检测。
- 质量规则配置。

## 17.4 AI 辅助 Mapping

这是未来值得重点探索的方向。

用户上传 Excel 后，AI 根据：

- 列名。
- 样例数据。
- 目标 Schema。
- 字段描述。
- 历史 Mapping。

自动生成 Mapping Definition。

但 AI 生成的 Mapping 必须经过：

1. JSON 结构校验。
2. 目标 Schema 校验。
3. 样例数据转换。
4. 人工确认。
5. 发布版本。

AI 不应直接绕过确定性 Mapping Engine 执行转换。

## 17.5 AI 数据访问

未来 SDH 可以成为企业 AI 应用的结构化数据基础设施。

例如：

```text
企业 AI 应用
    |
    +-- RAG
    |
    +-- Structured Data Query
    |
    +-- CRM Hub
    |
    +-- ERP Hub
    |
    +-- HR Hub
```

AI 应用通过标准化 API 获取业务数据，而不是针对每个企业、每个 CRM 系统重新开发数据接入逻辑。

---

# 18. 项目核心设计原则总结

1. Core 只提供通用能力，不承载具体业务领域。
2. 每个 Hub 独立管理自己的领域模型和业务数据。
3. Hub 之间不直接依赖。
4. 上层应用负责组合多个 Hub 的数据。
5. UniversalRecord 是通用交换模型，不是统一物理存储表。
6. 业务表采用固定核心字段 + JSONB 扩展字段。
7. Schema 使用 JSON Schema + SDH 扩展。
8. Mapping 采用配置驱动和白名单转换函数。
9. 已发布的 Schema 和 Mapping 使用不可变版本。
10. 原始数据、来源信息和转换过程必须可追溯。
11. 第一版采用模块化单体，不提前拆分微服务。
12. Java SDK 和 REST API 复用相同 Service 层。
13. 测试数据与项目代码同步维护。
14. 单元测试、集成测试、端到端测试从第一天开始建设。
15. 所有重要功能都必须有可重复执行的自动化测试。

**项目第一阶段不以代码量作为成功标准，而以能否通过真实、可重复、可自动化的 Demo，证明不同来源的数据可以稳定地转换成统一的标准业务模型作为成功标准。**