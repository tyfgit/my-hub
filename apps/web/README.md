# apps/web

对外 Web 站点（官网 / 营销页 / 内容站）。

- **技术栈**：Next.js 16（App Router）· TypeScript · Tailwind v4 · Motion。
- **推荐风格**：编辑排版 + 表现力。超大动态标题、Bento Grid 展示功能与案例、有节奏的滚动动效，可在首屏或关键区块少量使用液态玻璃 / 轻量 3D 作为记忆点。
- **视觉规则**：3D / WebGL 只做点缀并配性能预算与降级方案；文字可读性与对比度优先；页面需考虑 SEO（如果同时要做登录后的用户端，另拆 `apps/portal`）。
- **设计令牌**：`surface = "web"`（`packages/tokens/tokens.json`），舒展密度、较大圆角。
- **共享组件**：`@my-hub/ui`。
- **AI 风格 skill**：`frontend-design` + `minimalist-ui` 或后续按需加 `design-taste-frontend` / `ui-ux-pro-max`。

## 开发

```bash
pnpm --filter @my-hub/web dev        # http://localhost:3000
pnpm --filter @my-hub/web build
pnpm --filter @my-hub/web lint
```

- 脚手架基于 Next.js 16（Turbopack + Cache Components + Partial Prefetching）。
- 接口地址后续通过环境变量（如 `NEXT_PUBLIC_API_BASE_URL`）注入，禁止写入任何密钥。