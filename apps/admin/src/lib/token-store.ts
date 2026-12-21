/**
 * 令牌存储（FE-11）：
 * - accessToken 仅保存在内存，刷新页面后通过 refreshToken 静默恢复；
 * - refreshToken 存 localStorage（admin 内网场景可接受 XSS 风险），key 带前缀隔离。
 */
const REFRESH_TOKEN_KEY = 'myhub.admin.refreshToken'

let accessToken: string | null = null
let refreshToken: string | null = readStoredRefreshToken()
const listeners = new Set<() => void>()

function readStoredRefreshToken(): string | null {
  try {
    return window.localStorage.getItem(REFRESH_TOKEN_KEY)
  } catch {
    return null
  }
}

function emit(): void {
  for (const listener of listeners) listener()
}

export const tokenStore = {
  getAccessToken(): string | null {
    return accessToken
  },

  getRefreshToken(): string | null {
    return refreshToken
  },

  setTokens(tokens: { accessToken: string; refreshToken: string }): void {
    accessToken = tokens.accessToken
    refreshToken = tokens.refreshToken
    try {
      window.localStorage.setItem(REFRESH_TOKEN_KEY, tokens.refreshToken)
    } catch {
      // 存储不可用时仍保留内存态
    }
    emit()
  },

  setAccessToken(token: string): void {
    accessToken = token
  },

  clear(): void {
    accessToken = null
    refreshToken = null
    try {
      window.localStorage.removeItem(REFRESH_TOKEN_KEY)
    } catch {
      // ignore
    }
    emit()
  },

  subscribe(listener: () => void): () => void {
    listeners.add(listener)
    return () => {
      listeners.delete(listener)
    }
  },
}