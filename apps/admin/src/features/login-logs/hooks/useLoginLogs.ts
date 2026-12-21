import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { api } from '@/lib/api'

export interface LoginLogParams {
  userId?: string
  action?: string
  result?: string
  keyword?: string
  page: number
  size: number
}

export function useLoginLogsQuery(params: LoginLogParams) {
  return useQuery({
    queryKey: ['system', 'login-logs', params],
    queryFn: () => api.system.loginLogs.list(params),
    placeholderData: keepPreviousData,
  })
}