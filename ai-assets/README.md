# ai-assets

本目录集中存放本项目用到的 AI 资产：Agent Skills、工具、Agent 定义、执行/评测 Harness 以及编排图。所有子目录按资产类型划分，新增内容请放到对应目录。

## 目录结构

| 目录 | 用途 | 典型内容 |
|---|---|---|
| `skills/` | Agent Skills，每个 skill 一个子目录，包含 `SKILL.md` | 前端风格 skill、设计系统 skill、领域工作流 |
| `cli/` | 命令行工具及其封装、安装配置 | 外部 CLI 的包装脚本、命令注册、参数模板、版本锁定 |
| `tools/` | 非 CLI 的可复用脚本与本地小工具 | 安装/同步脚本、检查脚本、转换工具 |
| `agents/` | Agent 的角色定义、提示词、配置 | 子 agent 说明、系统提示词、模型/工具配置 |
| `harnesses/` | 运行与评测 agent 的 harness | 评测用例、回归脚本、测试夹具、评分规则 |
| `workflows/` | 编排图与流程定义 | Mermaid / draw.io / 截图 / 编排描述文件 |

## 约定

1. **每个资产自带说明**：新增 skill 时保留来源链接、版本/commit 和许可证信息；自研资产写清用途和输入输出。
2. **不提交密钥**：遵循仓库根目录 `AGENTS.md`，任何 API Key、Token、Cookie 等只能通过环境变量或本地 `.env` 提供，禁止写入本目录任何文件。
3. **固定版本**：从外部仓库安装的 skill 或工具，建议通过 git submodule 或锁定 commit/tag 的方式引入，便于复现和升级。
4. **保持扁平**：同一类资产直接放在对应目录下的一层子目录中，避免过深嵌套。
5. **安装位置**：工具实际的运行入口（如 `.claude/skills`、`.agents/skills`）可通过软链接或安装脚本指向 `ai-assets/`，以 `ai-assets/` 为唯一事实来源。

## 当前内容

### skills/

| Skill | 来源 | 用途 |
|---|---|---|
| `frontend-design` | anthropics/skills（官方） | 三端通用审美底座，避免模板化 AI 设计 |
| `minimalist-ui` | Leonxlnx/taste-skill-classics | 后台管理主风格（克制、编辑感极简）；按名显式调用 |
| `shadcn` | shadcn-ui/ui（官方） | 约束 `apps/admin` 按 shadcn/ui 组件、主题令牌与预设规范编码 |

每个 skill 目录下的 `SOURCE.md` 记录了来源仓库、路径、commit 与许可证。

### 其余目录

- `cli/`、`tools/`、`agents/`、`harnesses/`、`workflows/` 为空，等待填充。