import { createApiClient, type AuthResponse } from '@my-hub/api-client';

import { clearRefreshToken, loadRefreshToken, saveRefreshToken } from '@/lib/token-storage';

/**
 * 移动端会话：accessToken 只存内存；refreshToken 写入安全存储（Web 回退 localStorage），
 * 冷启动时通过 restoreSession() 用 refreshToken 换取新的会话。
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
    if (tokens.refreshToken) {
      void saveRefreshToken(tokens.refreshToken);
    }
    notify();
  },
  clear() {
    accessToken = null;
    refreshToken = null;
    void clearRefreshToken();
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

/** 冷启动恢复会话：读取持久化的 refreshToken 并轮换出新的 accessToken / refreshToken */
export async function restoreSession(): Promise<AuthResponse | null> {
  const stored = await loadRefreshToken();
  if (!stored) return null;
  refreshToken = stored;
  try {
    const result = await api.auth.refresh(stored);
    const nextAccess = result?.tokens?.accessToken;
    const nextRefresh = result?.tokens?.refreshToken;
    if (!nextAccess || !nextRefresh || !result?.user) {
      session.clear();
      return null;
    }
    session.setTokens({ accessToken: nextAccess, refreshToken: nextRefresh });
    return result;
  } catch {
    session.clear();
    return null;
  }
}

export const api = createApiClient({
  baseUrl: API_BASE,
  getAccessToken: () => session.getAccessToken(),
  refreshAccessToken: () => refreshSession(),
  onAuthFailure: () => session.clear(),
});

export type { AuthResponse };