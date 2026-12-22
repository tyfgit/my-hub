"use client";

import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from "react";
import type { AuthResponse, UserResponse } from "@my-hub/api-client";
import { api, refreshSession, session, takeLastRefreshedUser } from "@/lib/session";

export type AuthStatus = "restoring" | "anonymous" | "authenticated";

export interface CodeLoginInput {
  channel: "email" | "sms";
  target: string;
  code: string;
}

interface AuthContextValue {
  status: AuthStatus;
  user: UserResponse | null;
  /** 每次登录/退出递增，用于重置依赖会话的表单状态（如账号设置页） */
  sessionEpoch: number;
  loginPassword: (input: { username: string; password: string }) => Promise<void>;
  loginByCode: (input: CodeLoginInput) => Promise<void>;
  loginByOAuth: (provider: string, code: string, state: string) => Promise<void>;
  logout: () => Promise<void>;
  reloadUser: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [status, setStatus] = useState<AuthStatus>("restoring");
  const [user, setUser] = useState<UserResponse | null>(null);
  const [sessionEpoch, setSessionEpoch] = useState(0);

  useEffect(() => {
    let active = true;
    void (async () => {
      if (!session.getRefreshToken()) {
        if (active) setStatus("anonymous");
        return;
      }
      const refreshed = await refreshSession();
      if (!active) return;
      if (!refreshed) {
        setStatus("anonymous");
        return;
      }
      try {
        const nextUser: UserResponse | undefined = takeLastRefreshedUser() ?? (await api.me.get());
        if (!active) return;
        if (!nextUser?.id) {
          session.clear();
          setStatus("anonymous");
          return;
        }
        setUser(nextUser);
        setStatus("authenticated");
      } catch {
        if (!active) return;
        session.clear();
        setStatus("anonymous");
      }
    })();
    return () => {
      active = false;
    };
  }, []);

  useEffect(
    () =>
      session.subscribe(() => {
        if (!session.getRefreshToken()) {
          setUser(null);
          setStatus((prev) => (prev === "authenticated" ? "anonymous" : prev));
        }
      }),
    [],
  );

  const applyAuth = useCallback(async (result: AuthResponse | undefined) => {
    const accessToken = result?.tokens?.accessToken;
    const refreshToken = result?.tokens?.refreshToken;
    if (!accessToken || !refreshToken) {
      throw new Error("登录响应缺少令牌");
    }
    session.setTokens({ accessToken, refreshToken });
    let nextUser = result?.user;
    if (!nextUser?.id) {
      nextUser = await api.me.get();
    }
    if (!nextUser?.id) {
      session.clear();
      throw new Error("无法获取当前用户信息");
    }
    setUser(nextUser);
    setStatus("authenticated");
    setSessionEpoch((prev) => prev + 1);
  }, []);

  const loginPassword = useCallback(
    async (input: { username: string; password: string }) => {
      const result = await api.auth.loginPassword({
        username: input.username.trim().toLowerCase(),
        password: input.password,
        clientType: "WEB",
      });
      await applyAuth(result);
    },
    [applyAuth],
  );

  const loginByCode = useCallback(
    async (input: CodeLoginInput) => {
      const result = await api.auth.loginCode({
        channel: input.channel,
        target: input.target.trim(),
        code: input.code.trim(),
        clientType: "WEB",
      });
      await applyAuth(result);
    },
    [applyAuth],
  );

  const loginByOAuth = useCallback(
    async (provider: string, code: string, state: string) => {
      const result = await api.auth.loginOAuth(provider, { code, state, clientType: "WEB" });
      await applyAuth(result);
    },
    [applyAuth],
  );

  const logout = useCallback(async () => {
    try {
      await api.auth.logout();
    } catch {
      // 会话可能已失效，忽略并继续清理本地状态
    }
    session.clear();
    setUser(null);
    setStatus("anonymous");
    setSessionEpoch((prev) => prev + 1);
  }, []);

  const reloadUser = useCallback(async () => {
    const nextUser = await api.me.get();
    if (nextUser?.id) setUser(nextUser);
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({ status, user, sessionEpoch, loginPassword, loginByCode, loginByOAuth, logout, reloadUser }),
    [status, user, sessionEpoch, loginPassword, loginByCode, loginByOAuth, logout, reloadUser],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth 必须在 AuthProvider 内使用");
  return ctx;
}