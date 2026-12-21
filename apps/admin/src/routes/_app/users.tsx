import { createFileRoute } from '@tanstack/react-router'
import { RequirePermission } from '@/components/RequirePermission'
import { UsersPage } from '@/features/users/components/UsersPage'

export const Route = createFileRoute('/_app/users')({
  component: () => (
    <RequirePermission code="system:user:list">
      <UsersPage />
    </RequirePermission>
  ),
})