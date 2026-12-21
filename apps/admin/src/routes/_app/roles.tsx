import { createFileRoute } from '@tanstack/react-router'
import { RequirePermission } from '@/components/RequirePermission'
import { RolesPage } from '@/features/roles/components/RolesPage'

export const Route = createFileRoute('/_app/roles')({
  component: () => (
    <RequirePermission code="system:role:list">
      <RolesPage />
    </RequirePermission>
  ),
})