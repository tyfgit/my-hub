import { QueryClient } from '@tanstack/react-query'
import { isApiError } from '@my-hub/api-client'

export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      refetchOnWindowFocus: false,
      retry: (failureCount, error) => {
        // 业务错误 / 4xx 不重试；5xx 或网络错误最多重试一次
        if (isApiError(error) && error.httpStatus < 500) return false
        return failureCount < 1
      },
    },
  },
})