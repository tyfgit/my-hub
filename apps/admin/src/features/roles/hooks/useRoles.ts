import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api, type CreateRoleRequest, type UpdateRoleRequest } from '@/lib/api'

export interface RoleListParams {
  keyword?: string
  status?: string
  page: number
  size: number
}

export function useRolesQuery(params: RoleListParams) {
  return useQuery({
    queryKey: ['system', 'roles', params],
    queryFn: () => api.system.roles.list(params),
    placeholderData: keepPreviousData,
  })
}

export function useRoleDetailQuery(id: string | null) {
  return useQuery({
    queryKey: ['system', 'roles', 'detail', id],
    queryFn: () => api.system.roles.get(id ?? ''),
    enabled: Boolean(id),
  })
}

function useInvalidateSystem() {
  const queryClient = useQueryClient()
  return () => queryClient.invalidateQueries({ queryKey: ['system'] })
}

export function useCreateRole() {
  const invalidate = useInvalidateSystem()
  return useMutation({
    mutationFn: (body: CreateRoleRequest) => api.system.roles.create(body),
    onSuccess: () => void invalidate(),
  })
}

export function useUpdateRole() {
  const invalidate = useInvalidateSystem()
  return useMutation({
    mutationFn: ({ id, body }: { id: string; body: UpdateRoleRequest }) =>
      api.system.roles.update(id, body),
    onSuccess: () => void invalidate(),
  })
}

export function useDeleteRole() {
  const invalidate = useInvalidateSystem()
  return useMutation({
    mutationFn: (id: string) => api.system.roles.remove(id),
    onSuccess: () => void invalidate(),
  })
}

export function useAssignPermissions() {
  const invalidate = useInvalidateSystem()
  return useMutation({
    mutationFn: ({ id, permissionIds }: { id: string; permissionIds: string[] }) =>
      api.system.roles.assignPermissions(id, permissionIds),
    onSuccess: () => void invalidate(),
  })
}

export function usePermissionTreeQuery() {
  return useQuery({
    queryKey: ['system', 'permissions', 'tree'],
    queryFn: async () => (await api.system.permissions.tree()) ?? [],
  })
}