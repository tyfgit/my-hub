# packages/ui

`apps/admin` 与 `apps/web` 共用的 React 组件库。

- 组件只消费 `@my-hub/tokens` 的令牌，不写死颜色、圆角、动效时长。
- 基础组件保持中性、可主题化；业务组件按端放在各自 `apps/` 下，不要反向沉淀进来。
- 后续补充：构建配置、Storybook / 预览页、单元测试。