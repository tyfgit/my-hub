import { createRootRoute, Link, Outlet } from '@tanstack/react-router'
import { AuthProvider } from '@/features/auth/AuthProvider'

function RootLayout() {
  return (
    <AuthProvider>
      <Outlet />
    </AuthProvider>
  )
}

function NotFound() {
  return (
    <main className="flex min-h-screen flex-col items-center justify-center gap-3 bg-muted px-4">
      <p className="text-sm font-medium text-muted-foreground">404</p>
      <h1 className="text-lg font-semibold tracking-tight">页面不存在</h1>
      <Link to="/" className="text-sm font-medium text-primary underline-offset-4 hover:underline">
        返回控制台
      </Link>
    </main>
  )
}

export const Route = createRootRoute({
  component: RootLayout,
  notFoundComponent: NotFound,
})