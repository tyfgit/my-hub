# AGENTS.md

本文件面向在本仓库中工作的所有 AI 编码代理与自动化工具，规定密钥（Secret）的硬性使用规则。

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