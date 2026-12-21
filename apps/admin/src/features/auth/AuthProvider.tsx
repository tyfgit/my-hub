import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import type { AuthResponse, UserResponse } from '@my-hub/api-client'
import { api, refreshSession, takeLastRefreshedUser } from '@/lib/api'
import { queryClient } from '@/lib/query-client'
import { tokenStore } from '@/lib/token-store'
import { AuthContext, type AuthContextValue, type AuthStatus, type CodeLoginInput, type LoginInput, type RegisterInput } from './AuthContext'

export function AuthProvider({ children }: { children: ReactNode }) {
  const [status, setStatus] = useState<AuthStatus>('restoring')
  const [user, setUser] = useState<UserResponse | null>(null)

  // 刷新页面后：有 refreshToken 则静默刷新恢复内存 accessToken（FE-11）
  useEffect(() => {
    let active = true
    void (async () => {
      if (!tokenStore.getRefreshToken()) {
        if (active) setStatus('anonymous')
        return
      }
      try {
        const refreshed = await refreshSession()
        if (!active) return
        if (!refreshed) {
          setStatus('anonymous')
          return
        }
        const nextUser: UserResponse | undefined = takeLastRefreshedUser() ?? (await api.me.get())
        if (!active) return
        if (!nextUser?.id) {
          tokenStore.clear()
          setStatus('anonymous')
          return
        }
        setUser(nextUser)
        setStatus('authenticated')
      } catch {
        if (!active) return
        tokenStore.clear()
        setStatus('anonymous')
      }
    })()
    return () => {
      active = false
    }
  }, [])

  // 令牌被拦截器清理（刷新失败）时同步登出
  useEffect(
    () =>
      tokenStore.subscribe(() => {
        if (!tokenStore.getRefreshToken()) {
          setUser(null)
          setStatus((prev) => (prev === 'authenticated' ? 'anonymous' : prev))
        }
      }),
    [],
  )

  const applyAuth = useCallback(async (result: AuthResponse | undefined) => {
    const accessToken = result?.tokens?.accessToken
    const refreshToken = result?.tokens?.refreshToken
    if (!accessToken || !refreshToken) {
      throw new Error('登录响应缺少令牌')
    }
    tokenStore.setTokens({ accessToken, refreshToken })
    queryClient.clear()
    let nextUser = result?.user
    if (!nextUser?.id) {
      nextUser = await api.me.get()
    }
    if (!nextUser?.id) {
      tokenStore.clear()
      throw new Error('无法获取当前用户信息')
    }
    setUser(nextUser)
    setStatus('authenticated')
  }, [])

  const login = useCallback(
    async (input: LoginInput) => {
      const result = await api.auth.loginPassword({
        username: input.username.trim().toLowerCase(),
        password: input.password,
        clientType: 'ADMIN',
      })
      await applyAuth(result)
    },
    [applyAuth],
  )

  const loginByCode = useCallback(
    async (input: CodeLoginInput) => {
      const result = await api.auth.loginCode({
        channel: input.channel,
        target: input.target.trim(),
        code: input.code.trim(),
        clientType: 'ADMIN',
      })
      await applyAuth(result)
    },
    [applyAuth],
  )

  const loginByOAuth = useCallback(
    async (provider: string, code: string, state: string) => {
      const result = await api.auth.loginOAuth(provider, { code, state, clientType: 'ADMIN' })
      await applyAuth(result)
    },
    [applyAuth],
  )

  const register = useCallback(
    async (input: RegisterInput) => {
      const nickname = input.nickname?.trim()
      const result = await api.auth.register({
        username: input.username.trim().toLowerCase(),
        password: input.password,
        ...(nickname ? { nickname } : {}),
      })
      await applyAuth(result)
    },
    [applyAuth],
  )

  const logout = useCallback(async () => {
    try {
      await api.auth.logout()
    } catch {
      // 会话可能已失效，忽略并继续清理本地状态
    }
    tokenStore.clear()
    queryClient.clear()
    setUser(null)
    setStatus('anonymous')
  }, [])

  const reloadUser = useCallback(async () => {
    const nextUser = await api.me.get()
    if (nextUser?.id) setUser(nextUser)
  }, [])

  const value = useMemo<AuthContextValue>(
    () => ({
      status,
      user,
      permissions: user?.permissions ?? [],
      login,
      loginByCode,
      loginByOAuth,
      register,
      logout,
      reloadUser,
    }),
    [status, user, login, loginByCode, loginByOAuth, register, logout, reloadUser],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}