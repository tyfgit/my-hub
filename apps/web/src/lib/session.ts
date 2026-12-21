import { createApiClient, type AuthResponse } from "@my-hub/api-client";

const REFRESH_KEY = "myhub.web.refreshToken";

let accessToken: string | null = null;
const listeners = new Set<() => void>();

function notify() {
  for (const listener of listeners) listener();
}

/** 会话令牌存储：accessToken 仅存内存（FE-11），refreshToken 存 localStorage 以便刷新页面后静默恢复 */
export const session = {
  getAccessToken: (): string | null => accessToken,
  getRefreshToken: (): string | null => {
    if (typeof window === "undefined") return null;
    try {
      return window.localStorage.getItem(REFRESH_KEY);
    } catch {
      return null;
    }
  },
  setTokens(tokens: { accessToken?: string | null; refreshToken?: string | null }) {
    accessToken = tokens.accessToken ?? null;
    if (typeof window !== "undefined" && tokens.refreshToken) {
      try {
        window.localStorage.setItem(REFRESH_KEY, tokens.refreshToken);
      } catch {
        // 存储不可用时仅保留内存会话
      }
    }
    notify();
  },
  clear() {
    accessToken = null;
    if (typeof window !== "undefined") {
      try {
        window.localStorage.removeItem(REFRESH_KEY);
      } catch {
        // 忽略
      }
    }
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
let lastRefreshedUser: AuthResponse["user"] = undefined;

async function doRefresh(): Promise<boolean> {
  const refreshToken = session.getRefreshToken();
  if (!refreshToken) return false;
  try {
    const result = await api.auth.refresh(refreshToken);
    const access = result?.tokens?.accessToken;
    const nextRefresh = result?.tokens?.refreshToken;
    if (!access || !nextRefresh) {
      session.clear();
      return false;
    }
    session.setTokens({ accessToken: access, refreshToken: nextRefresh });
    if (result?.user) lastRefreshedUser = result.user;
    return true;
  } catch {
    session.clear();
    return false;
  }
}

/** 单飞刷新：并发 401 共享同一次 refresh，避免一次性 refreshToken 重放导致整族吊销 */
export function refreshSession(): Promise<boolean> {
  if (!refreshPromise) {
    refreshPromise = doRefresh().finally(() => {
      refreshPromise = null;
    });
  }
  return refreshPromise;
}

export function takeLastRefreshedUser(): AuthResponse["user"] {
  const user = lastRefreshedUser;
  lastRefreshedUser = undefined;
  return user;
}

export const api = createApiClient({
  baseUrl: "",
  getAccessToken: () => session.getAccessToken(),
  refreshAccessToken: () => refreshSession(),
  onAuthFailure: () => session.clear(),
});