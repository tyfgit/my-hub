# apps/mobile

移动 App（iOS / Android）。

- **技术栈**：Expo SDK 58 · React Native 0.88 · Expo Router（Typed Routes）· React Native Reanimated · expo-glass-effect · expo-symbols · @expo/ui。
- **推荐风格**：平台原生感 + 柔和空间层级。iOS 遵循 HIG 并在合适位置使用液态玻璃 / 软阴影，Android 遵循 Material 3 Expressive；大圆角卡片、底部标签栏、底部抽屉。
- **视觉规则**：触控区域不小于 44pt；动效服务于手势和状态过渡；不把 Web 的粗野或炫技风格直接搬进来；品牌色与字体尽量与 Web 对齐。
- **设计令牌**：`surface = "mobile"`（`packages/tokens/tokens.json`），触控友好密度与圆角。
- **共享组件**：`@my-hub/ui-mobile`。
- **AI 风格 skill**：`frontend-design` + 平台设计规范类 skill。

## 开发

```bash
pnpm --filter @my-hub/mobile start   # Expo Dev Server
pnpm --filter @my-hub/mobile android
pnpm --filter @my-hub/mobile typecheck
pnpm --filter @my-hub/mobile web     # 浏览器预览
```

- 模板自带 `src/` 结构、底部 Tab 与 Liquid Glass 相关依赖；样式暂以 React Native StyleSheet + `src/global.css` 变量为主。
- 说明：`NativeWind` / `Tamagui` 暂未启用，后续按设计令牌接入。