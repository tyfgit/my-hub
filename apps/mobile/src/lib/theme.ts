import tokens from '../../../../packages/tokens/tokens.json';

export type ColorScheme = 'light' | 'dark';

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