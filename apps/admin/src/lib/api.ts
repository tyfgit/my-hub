import { createApiClient, type AuthResponse } from '@my-hub/api-client'
import { tokenStore } from './token-store'

export type {
  AssignPermissionsRequest,
  AssignRolesRequest,
  CreateRoleRequest,
  CreateUserRequest,
  LoginLogResponse,
  PermissionNodeResponse,
  PermissionRequest,
  PermissionResponse,
  RoleAdminResponse,
  RoleDetailResponse,
  RoleOptionResponse,
  UpdateRoleRequest,
  UpdateUserRequest,
  UserAdminResponse,
} from '@my-hub/api-client'

let refreshPromise: Promise<boolean> | null = null
let lastUser: AuthResponse['user'] = undefined

async function doRefresh(): Promise<boolean> {
  const currentRefreshToken = tokenStore.getRefreshToken()
  if (!currentRefreshToken) return false
  try {
    const result = await api.auth.refresh(currentRefreshToken)
    const accessToken = result?.tokens?.accessToken
    const nextRefreshToken = result?.tokens?.refreshToken
    if (!accessToken || !nextRefreshToken) {
      tokenStore.clear()
      return false
    }
    tokenStore.setTokens({ accessToken, refreshToken: nextRefreshToken })
    if (result?.user) lastUser = result.user
    return true
  } catch {
    tokenStore.clear()
    return false
  }
}

/** 单飞刷新：并发 401 共享同一次 refresh，避免一次性 refreshToken 重放触发整族吊销 */
export function refreshSession(): Promise<boolean> {
  if (!refreshPromise) {
    refreshPromise = doRefresh().finally(() => {
      refreshPromise = null
    })
  }
  return refreshPromise
}

export function takeLastRefreshedUser(): AuthResponse['user'] {
  const user = lastUser
  lastUser = undefined
  return user
}

export const api = createApiClient({
  baseUrl: '',
  getAccessToken: () => tokenStore.getAccessToken(),
  refreshAccessToken: () => refreshSession(),
  onAuthFailure: () => tokenStore.clear(),
})