import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api, type PermissionRequest } from '@/lib/api'

export function usePermissionTree() {
  return useQuery({
    queryKey: ['system', 'permissions', 'tree'],
    queryFn: async () => (await api.system.permissions.tree()) ?? [],
  })
}

function useInvalidateSystem() {
  const queryClient = useQueryClient()
  return () => queryClient.invalidateQueries({ queryKey: ['system'] })
}

export function useCreatePermission() {
  const invalidate = useInvalidateSystem()
  return useMutation({
    mutationFn: (body: PermissionRequest) => api.system.permissions.create(body),
    onSuccess: () => void invalidate(),
  })
}

export function useUpdatePermission() {
  const invalidate = useInvalidateSystem()
  return useMutation({
    mutationFn: ({ id, body }: { id: string; body: PermissionRequest }) =>
      api.system.permissions.update(id, body),
    onSuccess: () => void invalidate(),
  })
}

export function useDeletePermission() {
  const invalidate = useInvalidateSystem()
  return useMutation({
    mutationFn: (id: string) => api.system.permissions.remove(id),
    onSuccess: () => void invalidate(),
  })
}