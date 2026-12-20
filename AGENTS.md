# AGENTS.md

本文件面向在本仓库中工作的所有 AI 编码代理与自动化工具，规定密钥（Secret）与 UI 设计的硬性使用规则。

## UI 设计原则（硬性规则）

编写或修改任何前端 UI（`apps/admin`、`apps/web`、`apps/mobile`）时，**必须先读取并遵守 `ai-assets/skills/` 下对应的 skill**，它们是本项目强制的 UI 设计原则：

- **全部前端**：`ai-assets/skills/frontend-design/SKILL.md` —— 禁止模板化 AI 默认审美（俗套字体、紫色渐变、千篇一律卡片），每个页面先定明确设计方向。
- **apps/admin**：额外强制 `ai-assets/skills/minimalist-ui/SKILL.md`（克制企业极简：中性底 + 单一强调色、紧凑密度、表格/表单为核心、动效仅用于状态反馈）与 `ai-assets/skills/shadcn/SKILL.md`（组件必须走 shadcn/ui，遵守其组合、表单、图标、主题令牌规范）。
- **apps/web**：编辑排版 + 表现力风格，3D/WebGL 仅点缀且有性能预算。
- **apps/mobile**：平台原生感（iOS HIG / Material 3），触控目标 ≥ 44pt。
- 三端颜色、圆角、间距、动效一律引用 `packages/tokens/tokens.json`（按 `surfaces.admin/web/mobile` 取密度配置），禁止硬编码。

## 开发规范（硬性规则）

`docs/standards/` 是本项目强制开发规范，动手前必须读取与任务相关的文档并遵守其中「必须/禁止」条款：

- MySQL 表设计与 SQL/迁移：`docs/standards/01-mysql-设计规范.md`
- Redis key/缓存/会话：`docs/standards/02-redis-设计规范.md`
- 后端模块分层与 Java 编码/测试：`docs/standards/03-后端模块与开发规范.md`
- HTTP API 契约与安全：`docs/standards/04-api-设计与开发规范.md`
- 三端 UI 设计细则：`docs/standards/05-ui-设计规范.md`
- 前端 monorepo 架构与编码：`docs/standards/06-前端架构与开发规范.md`

冲突裁决：本文件 > docs/standards > 产品方案/ADR。可工具校验的规则以 ArchUnit / turbo typecheck / lint 结果为准。

## 禁止写入密钥（硬性规则）

**绝对禁止**把任何密钥、凭证写入本仓库的文件中，包括但不限于：

- 源代码、配置文件（`*.json` / `*.yaml` / `*.yml` / `*.toml` / `*.ini`）、脚本、测试、文档、注释、示例代码
- `.env` 等本地环境文件、CI 配置、Dockerfile、构建脚本
- 提交信息（commit message）、PR 描述、代码注释、日志输出、测试夹具（fixture）

密钥范围包括：API Key、Access Key / Secret Key、Token、密码、私钥、证书、带账号密码的连接串、Webhook 地址中的 token、Cookie / Session 值等一切敏感凭证。

典型形态（仅用于识别，不得照抄为真实值）：

- `sk-...`、`AKIA...`、`ghp_...`、`xoxb-...` 开头的令牌
- `-----BEGIN ... PRIVATE KEY-----` 私钥块
- `postgres://user:password@host/db`、`redis://:password@host` 这类带凭证的连接串

## 密钥只能通过环境变量引入

1. 代码中一律通过环境变量读取密钥，例如：
   - Node.js：`process.env.API_KEY`
   - Python：`os.environ["API_KEY"]` / `os.getenv("API_KEY")`
   - Shell：`$API_KEY`
2. 需要说明变量名时，只在 `.env.example` 中写**空值或占位符**（如 `API_KEY=`、`API_KEY=your_api_key_here`），不得写入真实值。
3. 真实密钥只放在本地 `.env`（且已被 `.gitignore` 忽略）或运行环境 / CI 的 Secret 配置中，不进入仓库。
4. 密钥缺失时让程序明确报错提示「请设置环境变量 XXX」，不允许写默认密钥、内置兜底密钥或硬编码回退值。
5. 不要在任何输出（终端打印、日志、报错信息、测试快照、文档）中打印或回显环境变量的值。

## 发现密钥泄露时

- 不要复制、传播该密钥；
- 立即停止将其扩散到新文件，告知用户密钥所在位置，并建议吊销 / 轮换该密钥；
- 如密钥已进入 Git 历史，仅删除文件不够，必须轮换密钥并视情况清理历史。