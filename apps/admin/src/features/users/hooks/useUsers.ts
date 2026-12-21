import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api, type CreateUserRequest, type UpdateUserRequest } from '@/lib/api'

export interface UserListParams {
  keyword?: string
  status?: string
  page: number
  size: number
}

export function useUsersQuery(params: UserListParams) {
  return useQuery({
    queryKey: ['system', 'users', params],
    queryFn: () => api.system.users.list(params),
    placeholderData: keepPreviousData,
  })
}

export function useRoleOptionsQuery() {
  return useQuery({
    queryKey: ['system', 'roles', 'options'],
    queryFn: async () => (await api.system.roles.options()) ?? [],
  })
}

function useInvalidateSystem() {
  const queryClient = useQueryClient()
  return () => queryClient.invalidateQueries({ queryKey: ['system'] })
}

export function useCreateUser() {
  const invalidate = useInvalidateSystem()
  return useMutation({
    mutationFn: (body: CreateUserRequest) => api.system.users.create(body),
    onSuccess: () => void invalidate(),
  })
}

export function useUpdateUser() {
  const invalidate = useInvalidateSystem()
  return useMutation({
    mutationFn: ({ id, body }: { id: string; body: UpdateUserRequest }) =>
      api.system.users.update(id, body),
    onSuccess: () => void invalidate(),
  })
}

export function useUpdateUserStatus() {
  const invalidate = useInvalidateSystem()
  return useMutation({
    mutationFn: ({ id, status }: { id: string; status: string }) =>
      api.system.users.updateStatus(id, status),
    onSuccess: () => void invalidate(),
  })
}

export function useAssignUserRoles() {
  const invalidate = useInvalidateSystem()
  return useMutation({
    mutationFn: ({ id, roleIds }: { id: string; roleIds: string[] }) =>
      api.system.users.assignRoles(id, roleIds),
    onSuccess: () => void invalidate(),
  })
}

export function useDeleteUser() {
  const invalidate = useInvalidateSystem()
  return useMutation({
    mutationFn: (id: string) => api.system.users.remove(id),
    onSuccess: () => void invalidate(),
  })
}

export function useKickUser() {
  const invalidate = useInvalidateSystem()
  return useMutation({
    mutationFn: (id: string) => api.system.users.kick(id),
    onSuccess: () => void invalidate(),
  })
}