import { useState } from 'react'
import { Outlet, useNavigate, useRouterState } from '@tanstack/react-router'
import { KeyRound, LayoutDashboard, LogOut, ScrollText, ShieldCheck, Shield, Users, type LucideIcon } from 'lucide-react'
import { Link } from '@tanstack/react-router'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Spinner } from '@/components/ui/spinner'
import { cn } from '@/lib/utils'
import { useAuth } from '@/features/auth/hooks/useAuth'

interface NavItem {
  label: string
  to: string
  icon: LucideIcon
  enabled: boolean
}

const OVERVIEW_NAV: NavItem[] = [{ label: '概览', to: '/', icon: LayoutDashboard, enabled: true }]

/** M3 管理页占位入口：路由就绪后 enabled 改为 true 并补全页面 */
const MANAGEMENT_NAV: NavItem[] = [
  { label: '用户管理', to: '/users', icon: Users, enabled: false },
  { label: '角色管理', to: '/roles', icon: Shield, enabled: false },
  { label: '权限管理', to: '/permissions', icon: KeyRound, enabled: false },
  { label: '登录日志', to: '/login-logs', icon: ScrollText, enabled: false },
]

const ALL_NAV = [...OVERVIEW_NAV, ...MANAGEMENT_NAV]

export function AdminLayout() {
  const auth = useAuth()
  const pathname = useRouterState({ select: (state) => state.location.pathname })
  const navigate = useNavigate()
  const [loggingOut, setLoggingOut] = useState(false)

  const currentTitle = ALL_NAV.find((item) => item.to === pathname)?.label ?? '后台管理'
  const nickname = auth.user?.nickname || auth.user?.username || '未登录'
  const username = auth.user?.username ?? ''

  const handleLogout = async () => {
    setLoggingOut(true)
    try {
      await auth.logout()
      await navigate({ to: '/login' })
    } finally {
      setLoggingOut(false)
    }
  }

  return (
    <div className="flex min-h-screen bg-muted text-foreground">
      <aside className="sticky top-0 flex h-screen w-56 shrink-0 flex-col border-r border-sidebar-border bg-sidebar">
        <div className="flex h-14 items-center gap-2.5 border-b border-sidebar-border px-4">
          <div className="flex size-7 items-center justify-center rounded-md bg-primary text-primary-foreground">
            <ShieldCheck aria-hidden className="size-4" />
          </div>
          <div className="flex flex-col leading-tight">
            <span className="text-sm font-semibold tracking-tight">my-hub</span>
            <span className="text-[11px] text-muted-foreground">后台管理</span>
          </div>
        </div>

        <nav className="flex flex-1 flex-col gap-1 overflow-y-auto p-3" aria-label="主导航">
          {OVERVIEW_NAV.map((item) => (
            <NavLink key={item.to} item={item} />
          ))}
          <p className="mt-4 mb-1 px-2 text-[11px] font-medium tracking-wide text-muted-foreground">管理</p>
          {MANAGEMENT_NAV.map((item) => (
            <div
              key={item.to}
              aria-disabled="true"
              className="flex h-8 items-center justify-between gap-2 rounded-md px-2 text-sm text-muted-foreground/70"
            >
              <span className="flex items-center gap-2">
                <item.icon aria-hidden className="size-4" />
                {item.label}
              </span>
              <Badge variant="outline" className="h-4 px-1 text-[10px] font-normal text-muted-foreground">
                即将上线
              </Badge>
            </div>
          ))}
        </nav>

        <div className="border-t border-sidebar-border px-4 py-3 text-[11px] leading-relaxed text-muted-foreground">
          RBAC 权限模型 · 会话由 Redis 托管
        </div>
      </aside>

      <div className="flex min-w-0 flex-1 flex-col">
        <header className="sticky top-0 z-10 flex h-14 items-center justify-between border-b border-border bg-card px-6">
          <h1 className="text-sm font-medium">{currentTitle}</h1>
          <div className="flex items-center gap-3">
            <div className="flex flex-col items-end leading-tight">
              <span className="text-sm font-medium">{nickname}</span>
              <span className="text-xs text-muted-foreground">@{username}</span>
            </div>
            <Button variant="outline" size="sm" onClick={handleLogout} disabled={loggingOut}>
              {loggingOut ? <Spinner data-icon="inline-start" /> : <LogOut data-icon="inline-start" />}
              退出登录
            </Button>
          </div>
        </header>
        <main className="flex-1 p-6">
          <div className="mx-auto w-full max-w-[1440px]">
            <Outlet />
          </div>
        </main>
      </div>
    </div>
  )
}

function NavLink({ item }: { item: NavItem }) {
  const pathname = useRouterState({ select: (state) => state.location.pathname })
  const active = item.to === '/' ? pathname === '/' : pathname.startsWith(item.to)

  return (
    <Link
      to={item.to}
      className={cn(
        'flex h-8 items-center gap-2 rounded-md px-2 text-sm transition-colors',
        active
          ? 'bg-sidebar-accent font-medium text-sidebar-accent-foreground'
          : 'text-sidebar-foreground hover:bg-muted hover:text-foreground',
      )}
    >
      <item.icon aria-hidden className="size-4" />
      {item.label}
    </Link>
  )
}