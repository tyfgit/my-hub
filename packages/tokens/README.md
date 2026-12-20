# packages/tokens

三端（`admin` / `web` / `mobile`）共享的设计令牌，唯一事实来源为 `tokens.json`。

## 包含内容

- `color.light` / `color.dark`：背景、表面、文字、边框、强调色、状态色
- `typography`：字体族、字号、字重、行高
- `spacing` / `radius` / `shadow` / `motion` / `breakpoints`
- `surfaces.admin` / `surfaces.web` / `surfaces.mobile`：各端差异化配置（密度、圆角、控件高度、动效强度、内容最大宽度）

## 使用方式

- 后续可增加生成脚本，将 `tokens.json` 输出为各端产物：CSS variables（Tailwind v4 `@theme`）、TS 常量、移动端主题。
- 修改令牌时同步更新各端，避免出现第二套色板。

## 约定

- 新增语义色时同时补齐 `light` 和 `dark`。
- 组件中不要直接写死颜色/圆角/动效时长，统一引用令牌。
- 暗色模式与 `prefers-reduced-motion` 需在消费端实现。