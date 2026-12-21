import { createFileRoute } from '@tanstack/react-router'
import { RequirePermission } from '@/components/RequirePermission'
import { PermissionsPage } from '@/features/permissions/components/PermissionsPage'

export const Route = createFileRoute('/_app/permissions')({
  component: () => (
    <RequirePermission code="system:permission:list">
      <PermissionsPage />
    </RequirePermission>
  ),
})