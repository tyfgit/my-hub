import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { SessionResponse } from '@my-hub/api-client'
import { api } from '@/lib/api'

export const sessionsQueryKey = ['me', 'sessions'] as const

export function useSessions() {
  return useQuery<SessionResponse[]>({
    queryKey: sessionsQueryKey,
    queryFn: async () => (await api.me.listSessions()) ?? [],
  })
}

export function useRevokeSession() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (clientType: string) => api.me.revokeSession(clientType),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: sessionsQueryKey })
    },
  })
}