import { useEffect, useRef, useState } from 'react'
import { CircleAlert, Link2, Mail, MessageSquare, ShieldCheck, Unlink } from 'lucide-react'
import { toast } from 'sonner'
import type { IdentityResponse } from '@my-hub/api-client'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from '@/components/ui/alert-dialog'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Field, FieldGroup, FieldLabel } from '@/components/ui/field'
import { Input } from '@/components/ui/input'
import { Skeleton } from '@/components/ui/skeleton'
import { Spinner } from '@/components/ui/spinner'
import { describeAuthError } from '@/features/auth/error-messages'
import { isProviderEnabled, useAuthProviders } from '@/features/auth/hooks/useAuthProviders'
import { formatDateTime } from '@/features/system/constants'
import { api } from '@/lib/api'
import { useBindIdentity, useIdentities, useUnbindIdentity } from '../hooks/useIdentities'

const PROVIDER_LABEL: Record<string, string> = {
  password: '账号密码',
  email: '邮箱',
  phone: '手机号',
  wechat: '微信',
  qq: 'QQ',
}

type CodeChannel = 'email' | 'sms'

function providerLabel(provider: string | undefined): string {
  return (provider && PROVIDER_LABEL[provider]) || provider || '未知方式'
}

export function IdentitiesCard() {
  const identitiesQuery = useIdentities()
  const providersQuery = useAuthProviders()
  const bindMutation = useBindIdentity()
  const unbindMutation = useUnbindIdentity()

  const emailEnabled = isProviderEnabled(providersQuery.data, 'email-code')
  const smsEnabled = isProviderEnabled(providersQuery.data, 'sms-code')
  const bindChannels: CodeChannel[] = [
    ...(emailEnabled ? (['email'] as CodeChannel[]) : []),
    ...(smsEnabled ? (['sms'] as CodeChannel[]) : []),
  ]

  const [bindChannel, setBindChannel] = useState<CodeChannel | null>(null)
  const [bindTarget, setBindTarget] = useState('')
  const [bindCode, setBindCode] = useState('')
  const [bindCountdown, setBindCountdown] = useState(0)
  const [bindError, setBindError] = useState<string | null>(null)
  const [sendingBindCode, setSendingBindCode] = useState(false)

  const [unbinding, setUnbinding] = useState<IdentityResponse | null>(null)
  const [unbindTarget, setUnbindTarget] = useState('')
  const [unbindCode, setUnbindCode] = useState('')
  const [unbindCountdown, setUnbindCountdown] = useState(0)
  const [unbindError, setUnbindError] = useState<string | null>(null)
  const [sendingUnbindCode, setSendingUnbindCode] = useState(false)

  const countdownTimers = useRef<number[]>([])
  useEffect(() => {
    const timers = countdownTimers.current
    return () => {
      for (const timer of timers) window.clearInterval(timer)
      timers.length = 0
    }
  }, [])

  const startCountdown = (setter: React.Dispatch<React.SetStateAction<number>>) => {
    setter(60)
    const timer = window.setInterval(() => {
      setter((value) => {
        if (value <= 1) {
          window.clearInterval(timer)
          return 0
        }
        return value - 1
      })
    }, 1000)
    countdownTimers.current.push(timer)
  }

  const activeBindChannel: CodeChannel = bindChannel && bindChannels.includes(bindChannel)
    ? bindChannel
    : (bindChannels[0] ?? 'email')

  const sendBindCode = async () => {
    setBindError(null)
    if (!bindTarget.trim()) {
      setBindError(activeBindChannel === 'sms' ? '请输入手机号' : '请输入邮箱')
      return
    }
    setSendingBindCode(true)
    try {
      await api.auth.sendCode({
        channel: activeBindChannel,
        target: bindTarget.trim(),
        scene: 'bind',
      })
      toast.success('验证码已发送，5 分钟内有效')
      startCountdown(setBindCountdown)
    } catch (error) {
      setBindError(describeAuthError(error))
    } finally {
      setSendingBindCode(false)
    }
  }

  const submitBind = async () => {
    setBindError(null)
    if (!bindTarget.trim()) {
      setBindError(activeBindChannel === 'sms' ? '请输入手机号' : '请输入邮箱')
      return
    }
    if (!bindCode.trim()) {
      setBindError('请输入验证码')
      return
    }
    try {
      await bindMutation.mutateAsync({
        channel: activeBindChannel,
        target: bindTarget.trim(),
        code: bindCode.trim(),
      })
      toast.success('绑定成功')
      setBindTarget('')
      setBindCode('')
      setBindCountdown(0)
    } catch (error) {
      setBindError(describeAuthError(error))
    }
  }

  const openUnbind = (identity: IdentityResponse) => {
    setUnbindError(null)
    setUnbindTarget('')
    setUnbindCode('')
    setUnbindCountdown(0)
    setUnbinding(identity)
  }

  const needsCode = (identity: IdentityResponse | null) =>
    identity?.provider === 'email' || identity?.provider === 'phone'

  const sendUnbindCode = async () => {
    if (!unbinding) return
    setUnbindError(null)
    if (!unbindTarget.trim()) {
      setUnbindError(unbinding.provider === 'phone' ? '请输入原手机号' : '请输入原邮箱')
      return
    }
    setSendingUnbindCode(true)
    try {
      await api.auth.sendCode({
        channel: unbinding.provider === 'phone' ? 'sms' : 'email',
        target: unbindTarget.trim(),
        scene: 'unbind',
      })
      toast.success('验证码已发送，5 分钟内有效')
      startCountdown(setUnbindCountdown)
    } catch (error) {
      setUnbindError(describeAuthError(error))
    } finally {
      setSendingUnbindCode(false)
    }
  }

  const submitUnbind = async (identity: IdentityResponse) => {
    setUnbindError(null)
    try {
      if (needsCode(identity)) {
        if (!unbindCode.trim()) {
          setUnbindError('请输入验证码')
          return
        }
        await unbindMutation.mutateAsync({
          id: identity.id ?? '',
          body: {
            channel: identity.provider === 'phone' ? 'sms' : 'email',
            code: unbindCode.trim(),
          },
        })
      } else {
        await unbindMutation.mutateAsync({ id: identity.id ?? '' })
      }
      toast.success('已解绑')
      setUnbinding(null)
    } catch (error) {
      setUnbindError(describeAuthError(error))
    }
  }

  return (
    <Card className="shadow-xs">
      <CardHeader>
        <CardTitle className="flex items-center gap-2 text-base">
          <Link2 aria-hidden className="size-4" />
          登录方式
        </CardTitle>
        <CardDescription>管理当前账号已绑定的登录方式；至少需保留一种登录方式</CardDescription>
      </CardHeader>
      <CardContent className="flex flex-col gap-5">
        {identitiesQuery.isPending ? (
          <div className="flex flex-col gap-2">
            <Skeleton className="h-10 w-full" />
            <Skeleton className="h-10 w-full" />
          </div>
        ) : identitiesQuery.isError ? (
          <Alert variant="destructive">
            <CircleAlert aria-hidden />
            <AlertTitle>登录方式加载失败</AlertTitle>
            <AlertDescription>{describeAuthError(identitiesQuery.error)}</AlertDescription>
          </Alert>
        ) : (identitiesQuery.data ?? []).length === 0 ? (
          <p className="text-sm text-muted-foreground">暂未绑定任何登录方式</p>
        ) : (
          <ul className="flex flex-col divide-y divide-border rounded-md border border-border">
            {(identitiesQuery.data ?? []).map((identity) => (
              <li key={identity.id ?? identity.provider} className="flex items-center justify-between gap-3 px-3 py-2.5">
                <div className="flex min-w-0 items-center gap-2.5">
                  <div className="flex size-8 shrink-0 items-center justify-center rounded-md bg-muted">
                    {identity.provider === 'email' ? (
                      <Mail aria-hidden className="size-4" />
                    ) : identity.provider === 'phone' ? (
                      <MessageSquare aria-hidden className="size-4" />
                    ) : (
                      <ShieldCheck aria-hidden className="size-4" />
                    )}
                  </div>
                  <div className="flex min-w-0 flex-col leading-tight">
                    <div className="flex items-center gap-2">
                      <span className="text-sm font-medium">{providerLabel(identity.provider)}</span>
                      {identity.provider === 'password' ? <Badge variant="secondary">主账号</Badge> : null}
                    </div>
                    <span className="truncate text-xs text-muted-foreground">
                      {identity.displayValue || '—'}
                      {identity.createdAt ? ` · 绑定于 ${formatDateTime(identity.createdAt)}` : ''}
                    </span>
                  </div>
                </div>
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => openUnbind(identity)}
                >
                  <Unlink aria-hidden data-icon="inline-start" />
                  解绑
                </Button>
              </li>
            ))}
          </ul>
        )}

        <div className="flex flex-col gap-3 rounded-md border border-dashed border-border p-3">
          <div className="flex items-center justify-between gap-2">
            <div className="flex flex-col leading-tight">
              <span className="text-sm font-medium">绑定新方式</span>
              <span className="text-xs text-muted-foreground">
                {bindChannels.length === 0
                  ? '管理员尚未启用邮箱 / 手机验证码登录，暂不可绑定'
                  : '通过验证码验证后绑定到当前账号'}
              </span>
            </div>
          </div>

          {bindChannels.length > 0 ? (
            <div className="flex flex-col gap-3">
              {bindChannels.length > 1 ? (
                <div className="flex items-center gap-1">
                  {bindChannels.map((channel) => (
                    <Button
                      key={channel}
                      type="button"
                      size="sm"
                      variant={activeBindChannel === channel ? 'secondary' : 'ghost'}
                      className="h-8"
                      onClick={() => {
                        setBindChannel(channel)
                        setBindTarget('')
                        setBindCode('')
                        setBindError(null)
                      }}
                    >
                      {channel === 'sms' ? '手机号' : '邮箱'}
                    </Button>
                  ))}
                </div>
              ) : null}

              {bindError ? (
                <Alert variant="destructive">
                  <CircleAlert aria-hidden />
                  <AlertDescription>{bindError}</AlertDescription>
                </Alert>
              ) : null}

              <FieldGroup className="gap-3">
                <Field>
                  <FieldLabel htmlFor="bind-target">
                    {activeBindChannel === 'sms' ? '手机号' : '邮箱'}
                  </FieldLabel>
                  <Input
                    id="bind-target"
                    className="h-9"
                    placeholder={activeBindChannel === 'sms' ? '11 位手机号' : 'name@example.com'}
                    value={bindTarget}
                    onChange={(event) => setBindTarget(event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="bind-code">验证码</FieldLabel>
                  <div className="flex items-center gap-2">
                    <Input
                      id="bind-code"
                      className="h-9"
                      inputMode="numeric"
                      maxLength={6}
                      placeholder="6 位验证码"
                      value={bindCode}
                      onChange={(event) => setBindCode(event.target.value.replace(/\D/g, ''))}
                    />
                    <Button
                      type="button"
                      variant="outline"
                      className="h-9 shrink-0"
                      disabled={sendingBindCode || bindCountdown > 0 || bindTarget.trim().length === 0}
                      onClick={() => void sendBindCode()}
                    >
                      {sendingBindCode ? <Spinner data-icon="inline-start" /> : null}
                      {bindCountdown > 0 ? `${bindCountdown}s 后重发` : '发送验证码'}
                    </Button>
                  </div>
                </Field>
              </FieldGroup>
              <div className="flex justify-end">
                <Button
                  type="button"
                  size="sm"
                  disabled={bindMutation.isPending}
                  onClick={() => void submitBind()}
                >
                  {bindMutation.isPending ? <Spinner data-icon="inline-start" /> : null}
                  绑定
                </Button>
              </div>
            </div>
          ) : null}
        </div>
      </CardContent>

      <AlertDialog open={unbinding !== null} onOpenChange={(open) => !open && setUnbinding(null)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>解绑 {providerLabel(unbinding?.provider)}</AlertDialogTitle>
            <AlertDialogDescription>
              {unbinding?.displayValue ? `将解除与 ${unbinding.displayValue} 的绑定，` : ''}
              解绑后将无法使用该方式登录，且至少需保留一种登录方式。
            </AlertDialogDescription>
          </AlertDialogHeader>
          {needsCode(unbinding) ? (
            <div className="flex flex-col gap-3">
              <div className="flex flex-col gap-1.5">
                <label htmlFor="unbind-target" className="text-sm font-medium">
                  原{unbinding?.provider === 'phone' ? '手机号' : '邮箱'}
                </label>
                <Input
                  id="unbind-target"
                  className="h-9"
                  placeholder={unbinding?.provider === 'phone' ? '11 位手机号' : 'name@example.com'}
                  value={unbindTarget}
                  onChange={(event) => setUnbindTarget(event.target.value)}
                />
              </div>
              <div className="flex flex-col gap-1.5">
                <div className="flex items-center justify-between gap-2">
                  <label htmlFor="unbind-code" className="text-sm font-medium">
                    验证码
                  </label>
                  <Button
                    type="button"
                    variant="link"
                    size="sm"
                    className="h-auto px-0"
                    disabled={sendingUnbindCode || unbindCountdown > 0 || unbindTarget.trim().length === 0}
                    onClick={() => void sendUnbindCode()}
                  >
                    {unbindCountdown > 0 ? `${unbindCountdown}s 后可重发` : '发送验证码'}
                  </Button>
                </div>
                <Input
                  id="unbind-code"
                  className="h-9"
                  inputMode="numeric"
                  maxLength={6}
                  placeholder="6 位验证码"
                  value={unbindCode}
                  onChange={(event) => setUnbindCode(event.target.value.replace(/\D/g, ''))}
                />
              </div>
            </div>
          ) : null}
          {unbindError ? (
            <Alert variant="destructive">
              <CircleAlert aria-hidden />
              <AlertDescription>{unbindError}</AlertDescription>
            </Alert>
          ) : null}
          <AlertDialogFooter>
            <AlertDialogCancel>取消</AlertDialogCancel>
            <AlertDialogAction
              disabled={unbindMutation.isPending}
              onClick={(event) => {
                event.preventDefault()
                if (unbinding) void submitUnbind(unbinding)
              }}
            >
              {unbindMutation.isPending ? <Spinner data-icon="inline-start" /> : null}
              确认解绑
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </Card>
  )
}