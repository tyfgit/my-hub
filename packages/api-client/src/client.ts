import { ApiError } from './errors'
import type { components, paths } from './generated/schema'

export type Schemas = components['schemas']
export type AuthResponse = Schemas['AuthResponse']
export type TokenResponse = Schemas['TokenResponse']
export type UserResponse = Schemas['UserResponse']
export type SessionResponse = Schemas['SessionResponse']
export type IdentityResponse = Schemas['IdentityResponse']
export type ProviderResponse = Schemas['ProviderResponse']
export type ProvidersResponse = Schemas['ProvidersResponse']
export type RegisterRequest = Schemas['RegisterRequest']
export type LoginByPasswordRequest = Schemas['LoginByPasswordRequest']
export type SendCodeRequest = Schemas['SendCodeRequest']
export type LoginByCodeRequest = Schemas['LoginByCodeRequest']
export type LoginByOAuthRequest = Schemas['LoginByOAuthRequest']
export type OAuthAuthorizeUrlResponse = Schemas['OAuthAuthorizeUrlResponse']
export type BindIdentityRequest = Schemas['BindIdentityRequest']
export type UnbindIdentityRequest = Schemas['UnbindIdentityRequest']
export type BindOAuthRequest = Schemas['BindOAuthRequest']
export type ChangePasswordRequest = Schemas['ChangePasswordRequest']
export type UserAdminResponse = Schemas['UserAdminResponse']
export type CreateUserRequest = Schemas['CreateUserRequest']
export type UpdateUserRequest = Schemas['UpdateUserRequest']
export type UpdateUserStatusRequest = Schemas['UpdateUserStatusRequest']
export type AssignRolesRequest = Schemas['AssignRolesRequest']
export type RoleAdminResponse = Schemas['RoleAdminResponse']
export type RoleOptionResponse = Schemas['RoleOptionResponse']
export type RoleDetailResponse = Schemas['RoleDetailResponse']
export type CreateRoleRequest = Schemas['CreateRoleRequest']
export type UpdateRoleRequest = Schemas['UpdateRoleRequest']
export type AssignPermissionsRequest = Schemas['AssignPermissionsRequest']
export type PermissionResponse = Schemas['PermissionResponse']
export type PermissionNodeResponse = Schemas['PermissionNodeResponse']
export type PermissionRequest = Schemas['PermissionRequest']
export type LoginLogResponse = Schemas['LoginLogResponse']
export type PageResult<T> = { list?: T[]; total?: number; page?: number; size?: number }

type HttpMethod = 'get' | 'post' | 'put' | 'delete' | 'patch'

type Op<P extends keyof paths, M extends HttpMethod> = NonNullable<paths[P][M]>

type ResultOf<OpType> = OpType extends {
  responses: { 200: { content: { '*/*': infer R } } }
}
  ? R
  : never

type Unwrap<ResultType> = ResultType extends { data?: infer D } ? D : never

type Success<Path extends keyof paths, Method extends HttpMethod> = Unwrap<
  ResultOf<Op<Path, Method>>
>

export interface ApiClientOptions {
  /** 接口前缀，默认空串（同源 /api 由 Vite 代理或网关转发） */
  baseUrl?: string
  /** 自定义 fetch（测试/RN 可注入） */
  fetch?: typeof fetch
  /** 取当前 accessToken（内存态）；返回空值则不携带 Authorization */
  getAccessToken?: () => string | null | undefined
  /** 401 时刷新令牌；返回 true 表示已拿到新 accessToken，可重放一次原请求 */
  refreshAccessToken?: () => Promise<boolean>
  /** 刷新失败后的回调（清理状态、跳转登录） */
  onAuthFailure?: () => void
}

interface RequestOptions {
  method?: HttpMethod
  body?: unknown
  query?: Record<string, unknown>
  signal?: AbortSignal
  /** 是否携带 Bearer；默认 true */
  auth?: boolean
  /** 是否在 401 时尝试刷新并重放；默认 true */
  refreshOn401?: boolean
}

function buildQuery(query?: Record<string, unknown>): string {
  if (!query) return ''
  const params = new URLSearchParams()
  for (const [key, value] of Object.entries(query)) {
    if (value === undefined || value === null) continue
    params.set(key, String(value))
  }
  const qs = params.toString()
  return qs ? `?${qs}` : ''
}

function isResultEnvelope(value: unknown): value is {
  code: string
  message?: string
  data?: unknown
  traceId?: string
} {
  return (
    typeof value === 'object' &&
    value !== null &&
    'code' in value &&
    typeof (value as { code: unknown }).code === 'string'
  )
}

export class ApiClient {
  private readonly baseUrl: string
  private readonly fetchImpl: typeof fetch
  private readonly getAccessToken?: () => string | null | undefined
  private readonly refreshAccessToken?: () => Promise<boolean>
  private readonly onAuthFailure?: () => void

  constructor(options: ApiClientOptions = {}) {
    this.baseUrl = options.baseUrl ?? ''
    this.fetchImpl = options.fetch ?? globalThis.fetch.bind(globalThis)
    this.getAccessToken = options.getAccessToken
    this.refreshAccessToken = options.refreshAccessToken
    this.onAuthFailure = options.onAuthFailure
  }

  /** 通用请求：统一注入 Bearer、解包 Result、映射错误、401 刷新重放一次 */
  async request<T>(path: string, options: RequestOptions = {}): Promise<T> {
    const { method = 'get', body, query, signal, auth = true, refreshOn401 = true } = options

    const attempt = async (): Promise<Response> => {
      const headers: Record<string, string> = { Accept: 'application/json' }
      if (body !== undefined) headers['Content-Type'] = 'application/json'
      if (auth) {
        const token = this.getAccessToken?.()
        if (token) headers.Authorization = `Bearer ${token}`
      }
      return this.fetchImpl(`${this.baseUrl}${path}${buildQuery(query)}`, {
        method: method.toUpperCase(),
        headers,
        body: body === undefined ? undefined : JSON.stringify(body),
        signal,
      })
    }

    let response = await attempt()

    if (response.status === 401 && auth && refreshOn401 && this.refreshAccessToken) {
      let refreshed = false
      try {
        refreshed = await this.refreshAccessToken()
      } catch {
        refreshed = false
      }
      if (refreshed) {
        response = await attempt()
      } else {
        this.onAuthFailure?.()
      }
    } else if (response.status === 401 && auth && refreshOn401) {
      this.onAuthFailure?.()
    }

    const retryAfterHeader = response.headers.get('Retry-After')
    const retryAfterSeconds = retryAfterHeader ? Number(retryAfterHeader) : undefined

    let payload: unknown
    const text = await response.text()
    if (text) {
      try {
        payload = JSON.parse(text)
      } catch {
        payload = undefined
      }
    }

    if (!response.ok) {
      const envelope = isResultEnvelope(payload) ? payload : undefined
      throw new ApiError({
        code: envelope?.code ?? `HTTP_${response.status}`,
        message: envelope?.message ?? `请求失败（HTTP ${response.status}）`,
        httpStatus: response.status,
        traceId: envelope?.traceId,
        retryAfterSeconds: Number.isFinite(retryAfterSeconds) ? retryAfterSeconds : undefined,
      })
    }

    if (isResultEnvelope(payload)) {
      if (payload.code !== '0') {
        throw new ApiError({
          code: payload.code,
          message: payload.message ?? '请求失败',
          httpStatus: response.status,
          traceId: payload.traceId,
        })
      }
      return payload.data as T
    }

    return payload as T
  }

  readonly auth = {
    getProviders: () =>
      this.request<Success<'/api/v1/auth/providers', 'get'>>('/api/v1/auth/providers', {
        auth: false,
        refreshOn401: false,
      }),

    register: (body: RegisterRequest) =>
      this.request<Success<'/api/v1/auth/register', 'post'>>('/api/v1/auth/register', {
        method: 'post',
        body,
        auth: false,
        refreshOn401: false,
      }),

    loginPassword: (body: LoginByPasswordRequest) =>
      this.request<Success<'/api/v1/auth/login/password', 'post'>>('/api/v1/auth/login/password', {
        method: 'post',
        body,
        auth: false,
        refreshOn401: false,
      }),

    refresh: (refreshToken: string) =>
      this.request<Success<'/api/v1/auth/refresh', 'post'>>('/api/v1/auth/refresh', {
        method: 'post',
        body: { refreshToken },
        auth: false,
        refreshOn401: false,
      }),

    logout: () => this.request<Success<'/api/v1/auth/logout', 'post'>>('/api/v1/auth/logout', { method: 'post' }),

    /** 发送验证码：scene=login 可匿名；scene=bind/unbind 需已登录并携带 Bearer */
    sendCode: (body: SendCodeRequest) =>
      this.request<Success<'/api/v1/auth/code/send', 'post'>>('/api/v1/auth/code/send', {
        method: 'post',
        body,
        auth: body.scene === 'bind' || body.scene === 'unbind',
        refreshOn401: body.scene === 'bind' || body.scene === 'unbind',
      }),

    loginCode: (body: LoginByCodeRequest) =>
      this.request<Success<'/api/v1/auth/login/code', 'post'>>('/api/v1/auth/login/code', {
        method: 'post',
        body,
        auth: false,
        refreshOn401: false,
      }),

    oauthAuthorizeUrl: (provider: string, query?: { clientType?: string; redirectUri?: string }) =>
      this.request<Success<'/api/v1/auth/oauth/{provider}/authorize-url', 'get'>>(
        `/api/v1/auth/oauth/${encodeURIComponent(provider)}/authorize-url`,
        { query, auth: false, refreshOn401: false },
      ),

    loginOAuth: (provider: string, body: LoginByOAuthRequest) =>
      this.request<Success<'/api/v1/auth/login/oauth/{provider}', 'post'>>(
        `/api/v1/auth/login/oauth/${encodeURIComponent(provider)}`,
        { method: 'post', body, auth: false, refreshOn401: false },
      ),
  }

  readonly me = {
    get: () => this.request<Success<'/api/v1/me', 'get'>>('/api/v1/me'),

    listIdentities: () =>
      this.request<Success<'/api/v1/me/identities', 'get'>>('/api/v1/me/identities'),

    changePassword: (body: ChangePasswordRequest) =>
      this.request<Success<'/api/v1/me/password', 'put'>>('/api/v1/me/password', {
        method: 'put',
        body,
      }),

    listSessions: () => this.request<Success<'/api/v1/me/sessions', 'get'>>('/api/v1/me/sessions'),

    revokeSession: (clientType: string) =>
      this.request<Success<'/api/v1/me/sessions/{clientType}', 'delete'>>(
        `/api/v1/me/sessions/${encodeURIComponent(clientType)}`,
        { method: 'delete' },
      ),

    /** 绑定邮箱 / 手机号（需先 /auth/code/send scene=bind） */
    bindIdentity: (body: BindIdentityRequest) =>
      this.request<Success<'/api/v1/me/identities/bind', 'post'>>('/api/v1/me/identities/bind', {
        method: 'post',
        body,
      }),

    /** 解绑登录方式：邮箱 / 手机号需带 {channel, code}（scene=unbind） */
    unbindIdentity: (id: string, body?: UnbindIdentityRequest) =>
      this.request<Success<'/api/v1/me/identities/{id}', 'delete'>>(
        `/api/v1/me/identities/${encodeURIComponent(id)}`,
        { method: 'delete', body },
      ),

    /** 为当前用户发起第三方 OAuth 绑定：返回一次性 state 与授权 URL */
    oauthBindAuthorizeUrl: (provider: string, query?: { redirectUri?: string }) =>
      this.request<Success<'/api/v1/me/identities/oauth/{provider}/authorize-url', 'get'>>(
        `/api/v1/me/identities/oauth/${encodeURIComponent(provider)}/authorize-url`,
        { query },
      ),

    /** 第三方 OAuth 回调绑定 */
    bindOAuth: (provider: string, body: BindOAuthRequest) =>
      this.request<Success<'/api/v1/me/identities/oauth/{provider}/bind', 'post'>>(
        `/api/v1/me/identities/oauth/${encodeURIComponent(provider)}/bind`,
        { method: 'post', body },
      ),
  }

  readonly system = {
    users: {
      list: (query?: { keyword?: string; status?: string; page?: number; size?: number }) =>
        this.request<Success<'/api/v1/system/users', 'get'>>('/api/v1/system/users', { query }),

      get: (id: string) =>
        this.request<Success<'/api/v1/system/users/{id}', 'get'>>(
          `/api/v1/system/users/${encodeURIComponent(id)}`,
        ),

      create: (body: CreateUserRequest) =>
        this.request<Success<'/api/v1/system/users', 'post'>>('/api/v1/system/users', {
          method: 'post',
          body,
        }),

      update: (id: string, body: UpdateUserRequest) =>
        this.request<Success<'/api/v1/system/users/{id}', 'put'>>(
          `/api/v1/system/users/${encodeURIComponent(id)}`,
          { method: 'put', body },
        ),

      updateStatus: (id: string, status: string) =>
        this.request<Success<'/api/v1/system/users/{id}/status', 'put'>>(
          `/api/v1/system/users/${encodeURIComponent(id)}/status`,
          { method: 'put', body: { status } },
        ),

      assignRoles: (id: string, roleIds: string[]) =>
        this.request<Success<'/api/v1/system/users/{id}/roles', 'put'>>(
          `/api/v1/system/users/${encodeURIComponent(id)}/roles`,
          { method: 'put', body: { roleIds } },
        ),

      remove: (id: string) =>
        this.request<Success<'/api/v1/system/users/{id}', 'delete'>>(
          `/api/v1/system/users/${encodeURIComponent(id)}`,
          { method: 'delete' },
        ),

      kick: (id: string) =>
        this.request<Success<'/api/v1/system/users/{id}/sessions', 'delete'>>(
          `/api/v1/system/users/${encodeURIComponent(id)}/sessions`,
          { method: 'delete' },
        ),
    },

    roles: {
      list: (query?: { keyword?: string; status?: string; page?: number; size?: number }) =>
        this.request<Success<'/api/v1/system/roles', 'get'>>('/api/v1/system/roles', { query }),

      options: () =>
        this.request<Success<'/api/v1/system/roles/options', 'get'>>('/api/v1/system/roles/options'),

      get: (id: string) =>
        this.request<Success<'/api/v1/system/roles/{id}', 'get'>>(
          `/api/v1/system/roles/${encodeURIComponent(id)}`,
        ),

      create: (body: CreateRoleRequest) =>
        this.request<Success<'/api/v1/system/roles', 'post'>>('/api/v1/system/roles', {
          method: 'post',
          body,
        }),

      update: (id: string, body: UpdateRoleRequest) =>
        this.request<Success<'/api/v1/system/roles/{id}', 'put'>>(
          `/api/v1/system/roles/${encodeURIComponent(id)}`,
          { method: 'put', body },
        ),

      remove: (id: string) =>
        this.request<Success<'/api/v1/system/roles/{id}', 'delete'>>(
          `/api/v1/system/roles/${encodeURIComponent(id)}`,
          { method: 'delete' },
        ),

      assignPermissions: (id: string, permissionIds: string[]) =>
        this.request<Success<'/api/v1/system/roles/{id}/permissions', 'put'>>(
          `/api/v1/system/roles/${encodeURIComponent(id)}/permissions`,
          { method: 'put', body: { permissionIds } },
        ),
    },

    permissions: {
      tree: () =>
        this.request<Success<'/api/v1/system/permissions/tree', 'get'>>('/api/v1/system/permissions/tree'),

      create: (body: PermissionRequest) =>
        this.request<Success<'/api/v1/system/permissions', 'post'>>('/api/v1/system/permissions', {
          method: 'post',
          body,
        }),

      update: (id: string, body: PermissionRequest) =>
        this.request<Success<'/api/v1/system/permissions/{id}', 'put'>>(
          `/api/v1/system/permissions/${encodeURIComponent(id)}`,
          { method: 'put', body },
        ),

      remove: (id: string) =>
        this.request<Success<'/api/v1/system/permissions/{id}', 'delete'>>(
          `/api/v1/system/permissions/${encodeURIComponent(id)}`,
          { method: 'delete' },
        ),
    },

    loginLogs: {
      list: (query?: {
        userId?: string
        action?: string
        result?: string
        keyword?: string
        page?: number
        size?: number
      }) =>
        this.request<Success<'/api/v1/system/login-logs', 'get'>>('/api/v1/system/login-logs', { query }),
    },
  }
}

export function createApiClient(options: ApiClientOptions = {}): ApiClient {
  return new ApiClient(options)
}