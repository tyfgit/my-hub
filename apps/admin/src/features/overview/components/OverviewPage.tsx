import { CircleAlert, MonitorSmartphone, ShieldCheck, UserRound } from 'lucide-react'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Skeleton } from '@/components/ui/skeleton'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { ChangePasswordCard } from '@/features/account/components/ChangePasswordCard'
import { useRevokeSession, useSessions } from '@/features/account/hooks/useSessions'
import { describeAuthError } from '@/features/auth/error-messages'
import { useAuth } from '@/features/auth/hooks/useAuth'

const CLIENT_TYPE_LABEL: Record<string, string> = {
  ADMIN: '管理后台',
  WEB: 'Web 站点',
  MOBILE: '移动端',
}

const LOGIN_TYPE_LABEL: Record<string, string> = {
  PASSWORD: '账号密码',
  REFRESH: '令牌续期',
  EMAIL_CODE: '邮箱验证码',
  SMS_CODE: '手机验证码',
  WECHAT: '微信',
  QQ: 'QQ',
}

function labelOf(map: Record<string, string>, code: string | undefined): string {
  if (!code) return '—'
  return map[code.toUpperCase()] ?? code
}

function formatDateTime(value: string | undefined): string {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return date.toLocaleString('zh-CN', { hour12: false })
}

export function OverviewPage() {
  const auth = useAuth()
  const sessionsQuery = useSessions()
  const revokeMutation = useRevokeSession()
  const user = auth.user

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-col gap-1">
        <h2 className="text-lg font-semibold tracking-tight">概览</h2>
        <p className="text-sm text-muted-foreground">当前账号信息、会话与登录安全</p>
      </div>

      <div className="grid gap-4 lg:grid-cols-3">
        <Card className="shadow-xs lg:col-span-1">
          <CardHeader>
            <CardTitle className="flex items-center gap-2 text-sm">
              <UserRound aria-hidden className="size-4 text-muted-foreground" />
              账号信息
            </CardTitle>
          </CardHeader>
          <CardContent className="flex flex-col gap-4">
            <div className="flex items-center gap-3">
              <div className="flex size-10 items-center justify-center rounded-full bg-accent text-sm font-semibold text-accent-foreground">
                {(user?.nickname || user?.username || '?').slice(0, 1).toUpperCase()}
              </div>
              <div className="flex min-w-0 flex-col leading-tight">
                <span className="truncate text-sm font-medium">{user?.nickname || user?.username || '—'}</span>
                <span className="truncate text-xs text-muted-foreground">@{user?.username ?? '—'}</span>
              </div>
            </div>
            <dl className="grid grid-cols-[auto_1fr] gap-x-4 gap-y-2 text-sm">
              <dt className="text-muted-foreground">用户 ID</dt>
              <dd className="truncate font-mono text-xs leading-5">{user?.id ?? '—'}</dd>
              <dt className="text-muted-foreground">账号状态</dt>
              <dd>
                <Badge variant={user?.status === 'NORMAL' ? 'secondary' : 'destructive'}>
                  {user?.status === 'NORMAL' ? '正常' : (user?.status ?? '未知')}
                </Badge>
              </dd>
            </dl>
          </CardContent>
        </Card>

        <Card className="shadow-xs lg:col-span-2">
          <CardHeader>
            <CardTitle className="flex items-center gap-2 text-sm">
              <ShieldCheck aria-hidden className="size-4 text-muted-foreground" />
              我的权限
            </CardTitle>
            <CardDescription>权限由角色汇总而来，接口层仍以后端鉴权为准</CardDescription>
          </CardHeader>
          <CardContent>
            {auth.permissions.length > 0 ? (
              <div className="flex flex-wrap gap-1.5">
                {auth.permissions.map((code) => (
                  <Badge key={code} variant="outline" className="font-mono text-xs font-normal">
                    {code}
                  </Badge>
                ))}
              </div>
            ) : (
              <p className="text-sm text-muted-foreground">当前账号暂未分配任何权限码</p>
            )}
          </CardContent>
        </Card>

        <Card className="shadow-xs lg:col-span-2">
          <CardHeader>
            <CardTitle className="flex items-center gap-2 text-sm">
              <MonitorSmartphone aria-hidden className="size-4 text-muted-foreground" />
              登录会话
            </CardTitle>
            <CardDescription>各端当前有效会话；下线操作会吊销该端刷新令牌</CardDescription>
          </CardHeader>
          <CardContent>
            {sessionsQuery.isPending ? (
              <div className="flex flex-col gap-2">
                <Skeleton className="h-8 w-full" />
                <Skeleton className="h-8 w-full" />
                <Skeleton className="h-8 w-3/4" />
              </div>
            ) : sessionsQuery.isError ? (
              <Alert variant="destructive">
                <CircleAlert aria-hidden />
                <AlertTitle>会话列表加载失败</AlertTitle>
                <AlertDescription>{describeAuthError(sessionsQuery.error)}</AlertDescription>
              </Alert>
            ) : sessionsQuery.data.length === 0 ? (
              <p className="text-sm text-muted-foreground">暂无登录会话</p>
            ) : (
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead>客户端</TableHead>
                    <TableHead>登录方式</TableHead>
                    <TableHead>IP</TableHead>
                    <TableHead>登录时间</TableHead>
                    <TableHead className="text-right">操作</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {sessionsQuery.data.map((session) => {
                    const clientType = session.clientType ?? ''
                    return (
                      <TableRow key={clientType}>
                        <TableCell className="font-medium">
                          {labelOf(CLIENT_TYPE_LABEL, clientType)}
                        </TableCell>
                        <TableCell>{labelOf(LOGIN_TYPE_LABEL, session.loginType)}</TableCell>
                        <TableCell className="font-mono text-xs">{session.ip ?? '—'}</TableCell>
                        <TableCell className="text-xs text-muted-foreground">
                          {formatDateTime(session.loginAt)}
                        </TableCell>
                        <TableCell className="text-right">
                          {session.current ? (
                            <Badge variant="secondary">当前会话</Badge>
                          ) : (
                            <Button
                              variant="outline"
                              size="xs"
                              disabled={revokeMutation.isPending}
                              onClick={() => revokeMutation.mutate(clientType)}
                            >
                              下线
                            </Button>
                          )}
                        </TableCell>
                      </TableRow>
                    )
                  })}
                </TableBody>
              </Table>
            )}
          </CardContent>
        </Card>

        <ChangePasswordCard />
      </div>
    </div>
  )
}