# my-hub 开发规范（Standards）

本目录是 my-hub 的**强制开发规范**，对所有人类开发者与 AI 编码代理生效。入口约束见根目录 `AGENTS.md`。

## 目录

| 文档 | 适用范围 |
|---|---|
| [01-mysql-设计规范.md](01-mysql-设计规范.md) | 所有 MySQL 表结构、SQL、Flyway 迁移 |
| [02-redis-设计规范.md](02-redis-设计规范.md) | 所有 Redis key、缓存、会话、计数器 |
| [03-后端模块与开发规范.md](03-后端模块与开发规范.md) | `services/api` 模块划分、Java 编码、测试 |
| [04-api-设计与开发规范.md](04-api-设计与开发规范.md) | 所有 HTTP 接口契约与实现 |
| [05-ui-设计规范.md](05-ui-设计规范.md) | 三端视觉与交互设计 |
| [06-前端架构与开发规范.md](06-前端架构与开发规范.md) | `apps/*`、`packages/*` 架构与编码 |

## 效力与用法

- 措辞：**必须 / 禁止** = 硬性规则，违反即评审不通过；**建议** = 默认遵循，偏离需在 PR 说明理由。
- 冲突裁决顺序：`AGENTS.md`（密钥/UI 硬规则）> 本目录规范 > 产品方案 / ADR > 个人偏好。
- 规范变更走 PR 修改本目录文档，不允许代码先偏离、规范后补。
- AI 代理在动手前必须读取与任务相关的规范文档；能用工具校验的规则（ArchUnit、typecheck、lint）以工具结果为准。
- 参考基线：阿里巴巴 Java 开发手册、Google Java/TS Style、Spring Modulith、RESTful API 设计指南、WCAG 2.2、Apple HIG / Material 3；本目录只保留与本项目相关且可执行的条款。