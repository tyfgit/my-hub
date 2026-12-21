import { useQuery } from '@tanstack/react-query'
import type { ProvidersResponse } from '@my-hub/api-client'
import { api } from '@/lib/api'

export const authProvidersQueryKey = ['auth', 'providers'] as const

/** 登录方式清单：登录/注册页据此动态渲染入口与注册开关 */
export function useAuthProviders() {
  return useQuery<ProvidersResponse>({
    queryKey: authProvidersQueryKey,
    staleTime: 60_000,
    queryFn: async () => {
      const result = await api.auth.getProviders()
      return {
        registerEnabled: result?.registerEnabled ?? false,
        providers: result?.providers ?? [],
      }
    },
  })
}

export function isProviderEnabled(data: ProvidersResponse | undefined, code: string): boolean {
  return data?.providers?.some((provider) => provider.code === code && provider.enabled === true) ?? false
}