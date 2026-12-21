import { api } from '@/lib/api'

const PENDING_KEY = 'myhub_oauth_pending'

export interface PendingOAuth {
  provider: string
  state: string
}

export function readPendingOAuth(): PendingOAuth | null {
  try {
    const raw = sessionStorage.getItem(PENDING_KEY)
    if (!raw) return null
    const parsed = JSON.parse(raw) as Partial<PendingOAuth>
    if (typeof parsed.provider === 'string' && typeof parsed.state === 'string') {
      return { provider: parsed.provider, state: parsed.state }
    }
    return null
  } catch {
    return null
  }
}

export function clearPendingOAuth() {
  try {
    sessionStorage.removeItem(PENDING_KEY)
  } catch {
    // 忽略存储不可用
  }
}

/** 发起 OAuth 登录：获取授权地址并记录一次性 state，随后跳转第三方授权页 */
export async function startOAuthLogin(provider: string): Promise<void> {
  const result = await api.auth.oauthAuthorizeUrl(provider, { clientType: 'ADMIN' })
  if (!result?.url || !result.state) {
    throw new Error('无法获取授权地址')
  }
  sessionStorage.setItem(PENDING_KEY, JSON.stringify({ provider, state: result.state }))
  window.location.assign(result.url)
}