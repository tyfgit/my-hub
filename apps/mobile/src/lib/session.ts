import { createApiClient, type AuthResponse } from '@my-hub/api-client';

/**
 * 移动端会话：Demo 阶段 accessToken / refreshToken 仅保存在内存（未引入安全存储依赖）；
 * 应用冷启动后需要重新登录，后续接入 expo-secure-store 后可持久化 refreshToken。
 */
const API_BASE = process.env.EXPO_PUBLIC_API_BASE ?? 'http://localhost:8080';

let accessToken: string | null = null;
let refreshToken: string | null = null;
const listeners = new Set<() => void>();

function notify() {
  for (const listener of listeners) listener();
}

export const session = {
  getAccessToken: (): string | null => accessToken,
  getRefreshToken: (): string | null => refreshToken,
  setTokens(tokens: { accessToken?: string | null; refreshToken?: string | null }) {
    accessToken = tokens.accessToken ?? null;
    refreshToken = tokens.refreshToken ?? refreshToken;
    notify();
  },
  clear() {
    accessToken = null;
    refreshToken = null;
    notify();
  },
  subscribe(listener: () => void): () => void {
    listeners.add(listener);
    return () => {
      listeners.delete(listener);
    };
  },
};

let refreshPromise: Promise<boolean> | null = null;

async function doRefresh(): Promise<boolean> {
  if (!refreshToken) return false;
  try {
    const result = await api.auth.refresh(refreshToken);
    const nextAccess = result?.tokens?.accessToken;
    const nextRefresh = result?.tokens?.refreshToken;
    if (!nextAccess || !nextRefresh) {
      session.clear();
      return false;
    }
    session.setTokens({ accessToken: nextAccess, refreshToken: nextRefresh });
    return true;
  } catch {
    session.clear();
    return false;
  }
}

export function refreshSession(): Promise<boolean> {
  if (!refreshPromise) {
    refreshPromise = doRefresh().finally(() => {
      refreshPromise = null;
    });
  }
  return refreshPromise;
}

export const api = createApiClient({
  baseUrl: API_BASE,
  getAccessToken: () => session.getAccessToken(),
  refreshAccessToken: () => refreshSession(),
  onAuthFailure: () => session.clear(),
});

export type { AuthResponse };