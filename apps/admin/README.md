# apps/admin

后台管理应用（内部运营 / 管理端）。

- **技术栈**：React 19 · TypeScript · Vite 8 · Tailwind v4 · shadcn/ui（radix / nova preset）· TanStack Query / Table / Router · React Hook Form + Zod · ECharts。
- **推荐风格**：克制的企业级极简（Linear / Vercel / shadcn 风）。中性色底、单一强调色、清晰层级、信息密度高但留白有节制。
- **视觉规则**：以数据表格、筛选栏、表单、命令面板（⌘K）为核心；深色模式从第一天支持；动效只用于状态反馈（加载 / 成功 / 展开）；不使用玻璃拟态和重 3D 作为主视觉。
- **设计令牌**：`surface = "admin"`（`packages/tokens/tokens.json`），使用其中的紧凑密度与较小圆角。
- **共享组件**：`@my-hub/ui`。
- **AI 风格 skill**：`frontend-design`（底座）+ `minimalist-ui`（主风格）+ `shadcn`（组件规范）。

## 开发

```bash
pnpm --filter @my-hub/admin dev      # http://localhost:5173
pnpm --filter @my-hub/admin build
pnpm --filter @my-hub/admin lint
```

- `/api` 已通过 Vite 代理转发到 `http://localhost:8080`。
- 添加 shadcn 组件：`pnpm dlx shadcn@latest add <component>`（需在 `apps/admin` 目录下执行）。
- 未使用的模板资源（`src/App.css`、`src/assets/*`）可随时清理。