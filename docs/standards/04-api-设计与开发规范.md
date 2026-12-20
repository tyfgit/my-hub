# 04 · API 设计与开发规范

适用：`services/api` 全部 HTTP 接口；契约经 OpenAPI 输出给三端（`packages/api-client` 生成 SDK）。

## 1. 资源与路径

- AP-1【必须】REST 风格，前缀 `/api/v1`；路径用名词复数 + kebab-case（`/system/login-logs`）；层级 ≤ 3；禁止路径里出现动词（动作型用子资源，如 `POST /auth/logout`、`POST /auth/refresh` 属会话生命周期例外，需评审认可）。
- AP-2【必须】动词语义：GET 查询（安全幂等）、POST 创建/动作、PUT 全量更新（幂等）、PATCH 局部更新、DELETE 删除（幂等）。
- AP-3【必须】破坏性变更（删字段/改语义/改类型）必须升 `/v2`；同版本内只允许加可选字段；废弃接口标 `@Deprecated` + OpenAPI deprecated，保留至少一个迭代周期。

## 2. 响应与错误

- AP-4【必须】统一响应包 `Result{code, message, data, traceId}`；成功 `code="0"`；traceId 贯穿日志（MDC）。
- AP-5【必须】HTTP 状态码表达类别，业务细节在 `Result.code`：200 成功 / 201 创建 / 204 无体；400 参数错 / 401 未认证或会话失效 / 403 无权限 / 404 不存在 / 409 冲突（唯一键/状态冲突）/ 422 语义校验失败 / 429 限频 / 500 服务错。禁止一律 200 靠 body 区分。
- AP-6【必须】错误码分段（字符串）：`A0xxx` 认证（A0101 验证码错 / A0102 过期 / A0103 限频 / A0201 会话失效 / A0202 refresh 失效）、`A03xx` 权限、`B0xxx` 业务、`C0xxx` 系统依赖。错误码枚举集中 common，message 面向用户可读、不泄露内部实现与堆栈。
- AP-7【必须】500 响应禁止携带堆栈/SQL/内部类名；细节只进服务端日志（带 traceId）。

## 3. 数据契约

- AP-8【必须】JSON 字段 camelCase；时间 ISO-8601 带时区偏移（`2026-12-20T15:30:00+08:00`）；布尔用 true/false，不用 0/1。
- AP-9【必须】**雪花 ID（Long）在 JSON 中一律序列化为字符串**（超出 JS `Number.MAX_SAFE_INTEGER`），Jackson 全局配置，三端类型同步为 string。
- AP-10【必须】DTO 用 record + Bean Validation 注解；请求禁止接收多余字段绑定到实体（防 mass assignment）；响应只含前端需要的字段，PII 脱敏（邮箱/手机号）。
- AP-11【必须】分页：入参 `page`（1 起）+ `size`（默认 20，上限 100）+ 白名单排序字段；出参 `{list, total, page, size}`；信息流类深分页用 cursor。
- AP-12【必须】幂等：PUT/DELETE 天然幂等；有副作用的 POST（发送验证码除外，其以限频保护）在需要时支持 `Idempotency-Key` 头。

## 4. 安全

- AP-13【必须】每个端点显式声明访问策略：匿名（登录/发码等，必须限流）或 `@PreAuthorize("hasAuthority('…')")`；Security 默认拒绝，白名单放行；禁止 permitAll 兜底。
- AP-14【必须】认证用 `Authorization: Bearer <accessToken>`；token 禁止出现在 URL/query/日志；refresh 只走 `POST /auth/refresh` 请求体。
- AP-15【必须】CORS 白名单显式列出端口/域名；敏感操作（解绑/改权限）需二次校验；水平越权防护：按 id 访问资源必须校验归属或权限。
- AP-16【必须】限流分层：匿名认证类接口 IP+目标双维度；返回 429 且带 `Retry-After`。

## 5. 文档与三端协同

- AP-17【必须】公开接口必须有 springdoc 注解（`@Operation` 摘要、`@Schema` 关键字段、错误响应示例）；OpenAPI 文档是契约唯一来源。
- AP-18【必须】三端禁止手写 API 类型/请求函数，一律用 `packages/api-client` 由 OpenAPI 生成的 SDK；后端改契约→重新生成→三端 typecheck 兜底。
- AP-19【建议】新接口先评审契约（路径/DTO/错误码）再实现；联调走 Swagger UI（`/swagger-ui.html`，仅 dev）。

## 评审 Checklist

- [ ] 路径/动词/状态码合规；Result + 错误码分段正确；Long→String
- [ ] 每端点有显式鉴权策略；匿名接口有限流；无越权路径
- [ ] springdoc 注解齐全；SDK 重新生成且三端 typecheck 绿