# @my-hub/api-client

三端共用的接口 SDK 与类型定义（FE-5：API 类型与请求函数一律来自本包）。

## 结构

- `openapi.json`：后端 OpenAPI 契约快照（从 `/v3/api-docs` 导出）。
- `src/generated/schema.d.ts`：由 `openapi-typescript` 生成的类型，**禁止手改**。
- `src/client.ts`：手写运行时（`ApiClient`），统一处理 `baseUrl`、Bearer 注入、Result 解包、错误映射（`ApiError`）与 401 刷新重放一次。
- `src/index.ts`：公开导出。

## 更新契约（后端接口变更后）

```bash
# 1. 后端启动后导出契约快照
curl -s http://localhost:8080/v3/api-docs -o packages/api-client/openapi.json
# 2. 重新生成类型（与源码一并提交，见 FE-21）
pnpm --filter @my-hub/api-client run generate
```

> 生成器 `openapi-typescript` 依赖 TypeScript JS API，因此本包单独锁定 TS 5.9；其余包使用 TS 7。

## 使用

```ts
import { createApiClient, isApiError } from '@my-hub/api-client'

const api = createApiClient({
  getAccessToken: () => tokenStore.accessToken,
  refreshAccessToken: () => tokenStore.refresh(),
  onAuthFailure: () => tokenStore.clear(),
})

const res = await api.auth.loginPassword({ username, password, clientType: 'ADMIN' })
```