# infra

部署与运维资产的**唯一来源**：存储 provisioning 脚本、CI 配置、Dockerfile、环境编排、发布脚本等。本机实例目录（`D:\dev\mysql`、`D:\dev\redis\instances\my-hub`）只是本目录脚本的生成产物，可随时按仓库脚本重建。

## 目录约定

```
infra/
├── mysql/                      # MySQL 实例级 provisioning（只管库与账号，不建业务表）
│   ├── 01-create-database.sql      # 建库 my_hub + 字符集/排序规则
│   ├── 02-create-app-user.sql.tpl  # 建号授权模板（密码占位符，运行时从环境变量注入）
│   ├── provision.ps1               # 渲染模板 → root 执行 → 验收（跨库访问拒绝）
│   └── verify.ps1                  # 隔离验收：账号权限边界、字符集、连接参数
├── redis/                      # my-hub 专属 Redis 实例（127.0.0.1:6380, db0）
│   ├── redis.conf.tpl              # 配置模板（requirepass 占位，bind/protected-mode/port/dir）
│   ├── provision.ps1               # 生成实例目录/conf/启停脚本到 D:\dev\redis\instances\my-hub
│   ├── start-redis.ps1.tpl         # 启动脚本模板（RedisService.exe run）
│   ├── stop-redis.ps1.tpl          # 停止脚本模板
│   └── verify.ps1                  # NOAUTH 拒绝 / PING / 隔离读写验收
├── dev/
│   └── run-api.ps1                 # 本地启动后端：把仓库根 .env 读入进程环境（不回显值）后执行 mvnw spring-boot:run
└── （后续）ci/ docker/ deploy/
```

## 硬性规则

- **业务表 DDL 不在这里**：表结构唯一来源是 `services/api/src/main/resources/db/migration/`（Flyway），禁止在本目录或其他任何地方另存建表 SQL。
- 脚本内禁止出现真实密码/密钥：模板用占位符，执行时从环境变量注入（`MY_HUB_DB_PASSWORD`、`MY_HUB_REDIS_PASSWORD` 等，见根 `AGENTS.md`）；执行输出不回显密码。
- 所有脚本幂等可重跑；本机手改实例配置必须回写本目录模板，保持仓库为唯一事实源。
- 详细规范：`docs/standards/01-mysql-设计规范.md`（MY-25）、`docs/standards/02-redis-设计规范.md`（RD-21）。
- 使用方法：先设置 `MYSQL_ROOT_PASSWORD` / `MY_HUB_DB_USER` / `MY_HUB_DB_PASSWORD` / `MY_HUB_REDIS_PASSWORD`（见根 `.env.example`），再执行 `infra/mysql/provision.ps1` 与 `infra/redis/provision.ps1`；脚本自带 `verify.ps1` 隔离验收。
- 本地启动后端：填好根目录 `.env` 后执行 `pwsh -File infra/dev/run-api.ps1`（首次启动由 Flyway 自动执行 `services/api/src/main/resources/db/migration/` 下的迁移脚本）。