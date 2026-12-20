# 01 · MySQL 设计规范与原则

适用：`my_hub` 库（MySQL 8.4，InnoDB，`utf8mb4` / `utf8mb4_0900_ai_ci`）的全部表、SQL 与 Flyway 迁移。

## 1. 命名

- MY-1【必须】库/表/列名全小写下划线；表名用单数名词；禁止 MySQL 保留字（`order`、`desc` 等）。
- MY-2【必须】表名带业务域前缀：系统域 `sys_`，后续域按模块名（如 `cms_`）。同一域的前缀与后端模块一一对应。
- MY-3【必须】索引命名：唯一 `uk_<列语义>`、普通 `idx_<列语义>`；布尔列 `is_xxx` 或语义化状态名（`status`），值含义必须写进列 COMMENT。

## 2. 必备列与主键

- MY-4【必须】每表包含：
  - `id BIGINT UNSIGNED` 主键，应用侧雪花 ID（禁止自增暴露业务规模；JSON 出参转字符串，见 API 规范）。
  - `created_at` / `updated_at DATETIME(3)`，由 JPA Auditing 统一填充，禁止业务代码手改。
  - `deleted` 逻辑删除标记（见 MY-5）。
  - 存在并发更新的表加 `version INT`（JPA `@Version` 乐观锁）。
- MY-5【必须】逻辑删除，禁止物理 DELETE 业务数据：
  - 无业务唯一键的表：`deleted TINYINT(1) DEFAULT 0`。
  - **有业务唯一键的表**：`deleted BIGINT UNSIGNED DEFAULT 0`，删除时置为 `id`，且唯一索引必须包含 `deleted`（如 `uk_provider_uid(provider, provider_uid, deleted)`），避免"删后无法重建同值"冲突。
- MY-6【必须】时间统一 `DATETIME(3)`（不用 TIMESTAMP，规避 2038 与时区隐式转换）；全链路 Asia/Shanghai，JDBC 固定 `serverTimezone=Asia/Shanghai`。

## 3. 类型选择

- MY-7【必须】金额用 `BIGINT`（单位：分）或 `DECIMAL`，禁止 FLOAT/DOUBLE 存钱。
- MY-8【必须】状态/类型用 `TINYINT` + Java 枚举映射，COMMENT 写全枚举值；禁止魔法数字散落代码。
- MY-9【必须】字符串按实际上限选 `VARCHAR(n)`；超过 2000 字符才考虑 `TEXT` 且需评审；禁止无脑 `VARCHAR(255)`。
- MY-10【建议】JSON 列仅用于结构不稳定的附属信息（如平台原始资料快照）；需要检索的字段必须提升为实体列或生成列 + 索引。核心业务数据禁止只存 JSON。

## 4. 索引与约束

- MY-11【必须】业务唯一性必须落唯一索引兜底（并发写入靠 DB 约束，不靠"先查后插"）。
- MY-12【必须】禁止物理外键、触发器、存储过程、事件；引用完整性由应用层 + 索引保证。
- MY-13【必须】联合索引遵循最左前缀；区分度高的列在前；单表索引建议 ≤ 5 个，超出需评审。
- MY-14【必须】禁止前置通配 `LIKE '%x'`；深分页用 keyset（`WHERE id < ? ORDER BY id DESC LIMIT n`），禁止大 OFFSET。
- MY-15【建议】高频查询优先覆盖索引；上线前对核心查询 EXPLAIN，慢查询阈值 200ms。

## 5. SQL 与事务

- MY-16【必须】禁止 `SELECT *`（JPA 投影/DTO 查询明确列）；UPDATE/DELETE 必须带 WHERE 且走索引。
- MY-17【必须】事务边界在 application 层（`@Transactional`），查询用 `readOnly=true`；事务内禁止 HTTP/SMTP 等远程调用；事务保持短小。
- MY-18【必须】批量写入用 batch（JDBC `rewriteBatchedStatements=true` / JPA batch），禁止循环单条 insert 大列表。
- MY-19【必须】防隐式转换：字符串列传字符串、数字列传数字（`provider_uid` 是 VARCHAR，禁止按数字查询）。

## 6. 迁移（Flyway）

- MY-20【必须】所有 DDL/种子数据经 Flyway，文件位于启动模块 `db/migration`，命名 `V{yyyyMMdd}{NN}__{域}_{对象}.sql`（如 `V2026122001__system_user.sql`）。
- MY-21【必须】已应用的迁移禁止修改（checksum 校验）；变更只加新版本；DDL 与大 DML 分文件。
- MY-22【必须】迁移必须可在全新空库上一次跑通（CI 用 Testcontainers 验证）；种子数据（超管角色、权限树）幂等可重跑。

## 7. 安全

- MY-23【必须】PII（手机号/邮箱明文）只允许出现在凭证类表（如 `sys_user_identity`）；日志/审计表只存脱敏值；接口出参一律脱敏。
- MY-24【必须】连接账号最小权限：应用账号仅授权本库 DML+DDL（迁移期），禁止 root 连应用；凭据只经环境变量（见 `AGENTS.md`）。
- MY-25【必须】脚本统一维护：实例级 provisioning（建库/建号/授权/验收）集中在 `infra/mysql/` 版本化管理，密码用占位符 + 环境变量注入；**业务表 DDL 只允许存在于 Flyway 迁移目录**，禁止在 infra、文档、临时文件中另存散落的建表 SQL；本机实例目录视为脚本生成产物，可按仓库脚本重建。

## 评审 Checklist

- [ ] 命名/前缀/索引名合规；必备列齐全；唯一键含 `deleted`（若逻辑删除）
- [ ] 无物理外键/触发器；类型与枚举 COMMENT 完整
- [ ] 核心查询 EXPLAIN 通过；无 SELECT * / 深 OFFSET
- [ ] Flyway 命名正确、空库可重放；无密钥入库