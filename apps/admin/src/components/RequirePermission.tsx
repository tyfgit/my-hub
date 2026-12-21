import type { ReactNode } from 'react'
import { Link } from '@tanstack/react-router'
import { ShieldAlert } from 'lucide-react'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { useAuth } from '@/features/auth/hooks/useAuth'

interface RequirePermissionProps {
  code: string
  children: ReactNode
}

/** 路由级权限门控：无权限时展示 403 提示（接口层仍由后端强制鉴权） */
export function RequirePermission({ code, children }: RequirePermissionProps) {
  const { permissions } = useAuth()
  if (permissions.includes(code)) {
    return <>{children}</>
  }
  return (
    <div className="flex flex-col gap-4">
      <Alert variant="destructive">
        <ShieldAlert aria-hidden />
        <AlertTitle>无权限访问</AlertTitle>
        <AlertDescription>当前账号缺少权限码 {code}，请联系管理员授权后重试。</AlertDescription>
      </Alert>
      <div>
        <Button variant="outline" size="sm" asChild>
          <Link to="/">返回概览</Link>
        </Button>
      </div>
    </div>
  )
}