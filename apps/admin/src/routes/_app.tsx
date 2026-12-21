import { createFileRoute, Navigate } from '@tanstack/react-router'
import { AdminLayout } from '@/components/layout/AdminLayout'
import { FullScreenLoading } from '@/components/FullScreenLoading'
import { useAuth } from '@/features/auth/hooks/useAuth'

function AuthenticatedLayoutRoute() {
  const auth = useAuth()
  if (auth.status === 'restoring') return <FullScreenLoading label="正在恢复登录状态…" />
  if (auth.status !== 'authenticated') return <Navigate to="/login" replace />
  return <AdminLayout />
}

export const Route = createFileRoute('/_app')({
  component: AuthenticatedLayoutRoute,
})