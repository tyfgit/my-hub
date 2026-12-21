import { createFileRoute, Navigate } from '@tanstack/react-router'
import { FullScreenLoading } from '@/components/FullScreenLoading'
import { RegisterPage } from '@/features/auth/components/RegisterPage'
import { useAuth } from '@/features/auth/hooks/useAuth'

function RegisterRoute() {
  const auth = useAuth()
  if (auth.status === 'restoring') return <FullScreenLoading label="正在恢复登录状态…" />
  if (auth.status === 'authenticated') return <Navigate to="/" replace />
  return <RegisterPage />
}

export const Route = createFileRoute('/register')({
  component: RegisterRoute,
})