import * as SecureStore from 'expo-secure-store';
import { Platform } from 'react-native';

/**
 * 刷新令牌持久化：
 * - iOS / Android：系统安全存储（Keychain / Keystore），通过 expo-secure-store 读写；
 * - Web（Expo Web 调试）：回退到 localStorage；SSR 阶段直接返回 null。
 */
const REFRESH_TOKEN_KEY = 'myhub.mobile.refreshToken';

function webStorage(): Storage | null {
  if (typeof globalThis === 'undefined') return null;
  const candidate = (globalThis as { localStorage?: Storage }).localStorage;
  return candidate ?? null;
}

export async function loadRefreshToken(): Promise<string | null> {
  try {
    if (Platform.OS === 'web') {
      return webStorage()?.getItem(REFRESH_TOKEN_KEY) ?? null;
    }
    return await SecureStore.getItemAsync(REFRESH_TOKEN_KEY);
  } catch {
    return null;
  }
}

export async function saveRefreshToken(token: string): Promise<void> {
  try {
    if (Platform.OS === 'web') {
      webStorage()?.setItem(REFRESH_TOKEN_KEY, token);
      return;
    }
    await SecureStore.setItemAsync(REFRESH_TOKEN_KEY, token);
  } catch {
    // 安全存储不可用时不阻断登录流程，仅退化为仅内存会话
  }
}

export async function clearRefreshToken(): Promise<void> {
  try {
    if (Platform.OS === 'web') {
      webStorage()?.removeItem(REFRESH_TOKEN_KEY);
      return;
    }
    await SecureStore.deleteItemAsync(REFRESH_TOKEN_KEY);
  } catch {
    // 忽略清理失败
  }
}