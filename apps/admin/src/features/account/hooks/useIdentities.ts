import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { BindIdentityRequest, IdentityResponse, UnbindIdentityRequest } from '@my-hub/api-client'
import { api } from '@/lib/api'

export const identitiesQueryKey = ['me', 'identities'] as const

/** 当前用户已绑定的登录方式（脱敏展示） */
export function useIdentities() {
  return useQuery<IdentityResponse[]>({
    queryKey: identitiesQueryKey,
    queryFn: async () => (await api.me.listIdentities()) ?? [],
  })
}

export function useBindIdentity() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: BindIdentityRequest) => api.me.bindIdentity(body),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: identitiesQueryKey })
    },
  })
}

export function useUnbindIdentity() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, body }: { id: string; body?: UnbindIdentityRequest }) =>
      api.me.unbindIdentity(id, body),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: identitiesQueryKey })
    },
  })
}