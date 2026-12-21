import { createFileRoute, Navigate } from '@tanstack/react-router'
import { FullScreenLoading } from '@/components/FullScreenLoading'
import { LoginPage } from '@/features/auth/components/LoginPage'
import { useAuth } from '@/features/auth/hooks/useAuth'

function LoginRoute() {
  const auth = useAuth()
  if (auth.status === 'restoring') return <FullScreenLoading label="正在恢复登录状态…" />
  if (auth.status === 'authenticated') return <Navigate to="/" replace />
  return <LoginPage />
}

export const Route = createFileRoute('/login')({
  component: LoginRoute,
})