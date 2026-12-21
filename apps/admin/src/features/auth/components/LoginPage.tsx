import { useEffect, useRef, useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { Link } from '@tanstack/react-router'
import { CircleAlert, Mail, MessageSquare, QrCode, ShieldCheck } from 'lucide-react'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Field, FieldError, FieldGroup, FieldLabel } from '@/components/ui/field'
import { Input } from '@/components/ui/input'
import { Spinner } from '@/components/ui/spinner'
import { api } from '@/lib/api'
import { describeAuthError } from '../error-messages'
import { useAuth } from '../hooks/useAuth'
import { isProviderEnabled, useAuthProviders } from '../hooks/useAuthProviders'
import { startOAuthLogin } from '../oauth'
import { loginSchema, type LoginValues } from '../schemas'
import { AuthShell } from './AuthShell'

type LoginMode = 'password' | 'email-code' | 'sms-code'

const MODE_META: Record<LoginMode, { label: string; icon: typeof Mail; targetLabel: string; placeholder: string }> = {
  password: { label: '密码登录', icon: ShieldCheck, targetLabel: '用户名', placeholder: '请输入用户名' },
  'email-code': { label: '邮箱验证码', icon: Mail, targetLabel: '邮箱', placeholder: 'name@example.com' },
  'sms-code': { label: '手机验证码', icon: MessageSquare, targetLabel: '手机号', placeholder: '11 位手机号' },
}

export function LoginPage() {
  const auth = useAuth()
  const providersQuery = useAuthProviders()
  const [formError, setFormError] = useState<string | null>(null)
  const [mode, setMode] = useState<LoginMode>('password')
  const [target, setTarget] = useState('')
  const [code, setCode] = useState('')
  const [sendHint, setSendHint] = useState<string | null>(null)
  const [countdown, setCountdown] = useState(0)
  const timerRef = useRef<number | null>(null)

  const passwordEnabled = isProviderEnabled(providersQuery.data, 'password')
  const emailEnabled = isProviderEnabled(providersQuery.data, 'email-code')
  const smsEnabled = isProviderEnabled(providersQuery.data, 'sms-code')
  const wechatEnabled = isProviderEnabled(providersQuery.data, 'wechat')
  const qqEnabled = isProviderEnabled(providersQuery.data, 'qq')
  const registerEnabled = providersQuery.data?.registerEnabled === true

  const availableModes: LoginMode[] = [
    ...(passwordEnabled ? (['password'] as LoginMode[]) : []),
    ...(emailEnabled ? (['email-code'] as LoginMode[]) : []),
    ...(smsEnabled ? (['sms-code'] as LoginMode[]) : []),
  ]
  const activeMode: LoginMode = availableModes.includes(mode) ? mode : (availableModes[0] ?? 'password')
  const hasOAuth = wechatEnabled || qqEnabled

  useEffect(() => {
    if (countdown <= 0) return
    timerRef.current = window.setTimeout(() => setCountdown((value) => value - 1), 1000)
    return () => {
      if (timerRef.current) window.clearTimeout(timerRef.current)
    }
  }, [countdown])

  const form = useForm<LoginValues>({
    resolver: zodResolver(loginSchema),
    defaultValues: { username: '', password: '' },
  })

  const loginMutation = useMutation({
    mutationFn: (values: LoginValues) => auth.login(values),
  })

  const codeLoginMutation = useMutation({
    mutationFn: () =>
      auth.loginByCode({ channel: activeMode === 'sms-code' ? 'sms' : 'email', target, code }),
  })

  const sendCodeMutation = useMutation({
    mutationFn: async () => {
      setSendHint(null)
      await api.auth.sendCode({
        channel: activeMode === 'sms-code' ? 'sms' : 'email',
        target: target.trim(),
        scene: 'login',
      })
    },
    onSuccess: () => {
      setSendHint('验证码已发送，5 分钟内有效')
      setCountdown(60)
    },
    onError: (error) => {
      setFormError(describeAuthError(error))
    },
  })

  const onSubmitPassword = form.handleSubmit(async (values) => {
    setFormError(null)
    try {
      await loginMutation.mutateAsync(values)
    } catch (error) {
      setFormError(describeAuthError(error))
    }
  })

  const onSubmitCode = async () => {
    setFormError(null)
    if (!target.trim()) {
      setFormError(activeMode === 'sms-code' ? '请输入手机号' : '请输入邮箱')
      return
    }
    if (!code.trim()) {
      setFormError('请输入验证码')
      return
    }
    try {
      await codeLoginMutation.mutateAsync()
    } catch (error) {
      setFormError(describeAuthError(error))
    }
  }

  const handleOAuth = async (provider: string) => {
    setFormError(null)
    try {
      await startOAuthLogin(provider)
    } catch (error) {
      setFormError(describeAuthError(error))
    }
  }

  const description =
    availableModes.length > 0
      ? '使用账号密码或已开启的验证方式登录后台管理控制台'
      : '当前未启用任何登录方式，请联系管理员'

  return (
    <AuthShell
      title="登录"
      description={description}
      footer={
        registerEnabled ? (
          <p className="text-xs text-muted-foreground">
            还没有账号？
            <Link to="/register" className="font-medium text-primary underline-offset-4 hover:underline">
              创建账号
            </Link>
          </p>
        ) : (
          <p className="text-xs text-muted-foreground">当前未开放注册，请联系管理员</p>
        )
      }
    >
      {providersQuery.isPending ? (
        <div className="flex items-center justify-center gap-2 py-6 text-sm text-muted-foreground">
          <Spinner data-icon="inline-start" />
          正在加载登录方式…
        </div>
      ) : providersQuery.isError ? (
        <Alert variant="destructive">
          <CircleAlert aria-hidden />
          <AlertTitle>登录方式加载失败</AlertTitle>
          <AlertDescription>{describeAuthError(providersQuery.error)}</AlertDescription>
        </Alert>
      ) : availableModes.length === 0 ? (
        <Alert>
          <CircleAlert aria-hidden />
          <AlertTitle>暂无可用的登录方式</AlertTitle>
          <AlertDescription>当前未启用任何登录方式，请联系管理员。</AlertDescription>
        </Alert>
      ) : (
        <div className="flex flex-col gap-5">
          {formError ? (
            <Alert variant="destructive">
              <CircleAlert aria-hidden />
              <AlertTitle>登录失败</AlertTitle>
              <AlertDescription>{formError}</AlertDescription>
            </Alert>
          ) : null}

          {availableModes.length > 1 ? (
            <div role="tablist" aria-label="登录方式" className="grid grid-cols-2 gap-1 rounded-md bg-muted p-1">
              {availableModes.map((item) => {
                const Meta = MODE_META[item]
                const active = activeMode === item
                return (
                  <Button
                    key={item}
                    type="button"
                    role="tab"
                    aria-selected={active}
                    variant={active ? 'secondary' : 'ghost'}
                    size="sm"
                    className="h-8 justify-center gap-1.5"
                    onClick={() => {
                      setMode(item)
                      setFormError(null)
                      setSendHint(null)
                    }}
                  >
                    <Meta.icon aria-hidden data-icon="inline-start" />
                    {Meta.label}
                  </Button>
                )
              })}
            </div>
          ) : null}

          {activeMode === 'password' ? (
            <form noValidate onSubmit={onSubmitPassword} className="flex flex-col gap-5">
              <FieldGroup className="gap-4">
                <Field data-invalid={form.formState.errors.username ? true : undefined}>
                  <FieldLabel htmlFor="username">用户名</FieldLabel>
                  <Input
                    id="username"
                    className="h-9"
                    autoComplete="username"
                    autoFocus
                    placeholder="请输入用户名"
                    aria-invalid={form.formState.errors.username ? true : undefined}
                    {...form.register('username')}
                  />
                  <FieldError errors={[form.formState.errors.username]} />
                </Field>
                <Field data-invalid={form.formState.errors.password ? true : undefined}>
                  <FieldLabel htmlFor="password">密码</FieldLabel>
                  <Input
                    id="password"
                    type="password"
                    className="h-9"
                    autoComplete="current-password"
                    placeholder="请输入密码"
                    aria-invalid={form.formState.errors.password ? true : undefined}
                    {...form.register('password')}
                  />
                  <FieldError errors={[form.formState.errors.password]} />
                </Field>
              </FieldGroup>
              <Button type="submit" size="lg" className="h-9 w-full" disabled={loginMutation.isPending}>
                {loginMutation.isPending ? <Spinner data-icon="inline-start" /> : null}
                {loginMutation.isPending ? '登录中…' : '登录'}
              </Button>
            </form>
          ) : (
            <form
              noValidate
              onSubmit={(event) => {
                event.preventDefault()
                void onSubmitCode()
              }}
              className="flex flex-col gap-5"
            >
              <FieldGroup className="gap-4">
                <Field>
                  <FieldLabel htmlFor="code-target">{MODE_META[activeMode].targetLabel}</FieldLabel>
                  <Input
                    id="code-target"
                    className="h-9"
                    autoComplete={activeMode === 'sms-code' ? 'tel' : 'email'}
                    autoFocus
                    placeholder={MODE_META[activeMode].placeholder}
                    value={target}
                    onChange={(event) => setTarget(event.target.value)}
                  />
                </Field>
                <Field>
                  <div className="flex items-center justify-between gap-2">
                    <FieldLabel htmlFor="code-value">验证码</FieldLabel>
                    {sendHint ? <span className="text-xs text-muted-foreground">{sendHint}</span> : null}
                  </div>
                  <div className="flex items-center gap-2">
                    <Input
                      id="code-value"
                      className="h-9"
                      inputMode="numeric"
                      autoComplete="one-time-code"
                      maxLength={6}
                      placeholder="6 位验证码"
                      value={code}
                      onChange={(event) => setCode(event.target.value.replace(/\D/g, ''))}
                    />
                    <Button
                      type="button"
                      variant="outline"
                      className="h-9 shrink-0"
                      disabled={sendCodeMutation.isPending || countdown > 0 || target.trim().length === 0}
                      onClick={() => sendCodeMutation.mutate()}
                    >
                      {sendCodeMutation.isPending ? <Spinner data-icon="inline-start" /> : null}
                      {countdown > 0 ? `${countdown}s 后重发` : '发送验证码'}
                    </Button>
                  </div>
                </Field>
              </FieldGroup>
              <Button type="submit" size="lg" className="h-9 w-full" disabled={codeLoginMutation.isPending}>
                {codeLoginMutation.isPending ? <Spinner data-icon="inline-start" /> : null}
                {codeLoginMutation.isPending ? '登录中…' : '登录'}
              </Button>
            </form>
          )}

          {hasOAuth ? (
            <div className="flex flex-col gap-2">
              <div className="flex items-center gap-2 text-xs text-muted-foreground">
                <span className="h-px flex-1 bg-border" />
                第三方登录
                <span className="h-px flex-1 bg-border" />
              </div>
              <div className="flex flex-col gap-2">
                {wechatEnabled ? (
                  <Button type="button" variant="outline" className="h-9 w-full" onClick={() => handleOAuth('wechat')}>
                    <QrCode aria-hidden data-icon="inline-start" />
                    微信登录
                  </Button>
                ) : null}
                {qqEnabled ? (
                  <Button type="button" variant="outline" className="h-9 w-full" onClick={() => handleOAuth('qq')}>
                    <QrCode aria-hidden data-icon="inline-start" />
                    QQ 登录
                  </Button>
                ) : null}
              </div>
            </div>
          ) : null}
        </div>
      )}
    </AuthShell>
  )
}