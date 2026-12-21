import { useEffect, useState } from 'react';
import { Appearance } from 'react-native';

import tokens from '../../../../packages/tokens/tokens.json';

export type ColorScheme = 'light' | 'dark';

/**
 * 跟随系统外观的颜色模式。
 * 首次渲染固定返回 light，保证与 SSR/首屏一致，避免 hydration 不一致导致的颜色错乱；
 * 挂载后再切换到真实系统模式并监听变化。
 */
export function useAppColorScheme(): ColorScheme {
  const [scheme, setScheme] = useState<ColorScheme>('light');
  useEffect(() => {
    const sync = (next: string | null | undefined) => setScheme(next === 'dark' ? 'dark' : 'light');
    sync(Appearance.getColorScheme());
    const subscription = Appearance.addChangeListener(({ colorScheme }) => sync(colorScheme));
    return () => subscription.remove();
  }, []);
  return scheme;
}

export const palette = tokens.color;
export const typography = tokens.typography;
export const radius = tokens.radius;
export const spacing = tokens.spacing;

/** 取当前模式下的色板（对齐 packages/tokens/tokens.json） */
export function colorsOf(scheme: ColorScheme | null | undefined) {
  return scheme === 'dark' ? palette.dark : palette.light;
}

/** 移动端圆角使用 surface=mobile 的密度配置 */
export const mobileRadius = tokens.surfaces.mobile.radius;
export const minTouchTarget = tokens.surfaces.mobile.minTouchTarget;