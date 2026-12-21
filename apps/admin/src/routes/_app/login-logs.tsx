import { createFileRoute } from '@tanstack/react-router'
import { RequirePermission } from '@/components/RequirePermission'
import { LoginLogsPage } from '@/features/login-logs/components/LoginLogsPage'

export const Route = createFileRoute('/_app/login-logs')({
  component: () => (
    <RequirePermission code="system:log:list">
      <LoginLogsPage />
    </RequirePermission>
  ),
})