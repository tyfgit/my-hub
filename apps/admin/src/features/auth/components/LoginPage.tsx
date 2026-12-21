import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { Link } from '@tanstack/react-router'
import { CircleAlert } from 'lucide-react'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Field, FieldError, FieldGroup, FieldLabel } from '@/components/ui/field'
import { Input } from '@/components/ui/input'
import { Spinner } from '@/components/ui/spinner'
import { describeAuthError } from '../error-messages'
import { useAuth } from '../hooks/useAuth'
import { isProviderEnabled, useAuthProviders } from '../hooks/useAuthProviders'
import { loginSchema, type LoginValues } from '../schemas'
import { AuthShell } from './AuthShell'

export function LoginPage() {
  const auth = useAuth()
  const providersQuery = useAuthProviders()
  const [formError, setFormError] = useState<string | null>(null)

  const form = useForm<LoginValues>({
    resolver: zodResolver(loginSchema),
    defaultValues: { username: '', password: '' },
  })

  const loginMutation = useMutation({
    mutationFn: (values: LoginValues) => auth.login(values),
  })

  const onSubmit = form.handleSubmit(async (values) => {
    setFormError(null)
    try {
      await loginMutation.mutateAsync(values)
    } catch (error) {
      setFormError(describeAuthError(error))
    }
  })

  const passwordEnabled = isProviderEnabled(providersQuery.data, 'password')
  const registerEnabled = providersQuery.data?.registerEnabled === true

  return (
    <AuthShell
      title="登录"
      description="使用账号密码登录后台管理控制台"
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
      ) : !passwordEnabled ? (
        <Alert>
          <CircleAlert aria-hidden />
          <AlertTitle>暂无可用的登录方式</AlertTitle>
          <AlertDescription>当前未启用账号密码登录，请联系管理员。</AlertDescription>
        </Alert>
      ) : (
        <form noValidate onSubmit={onSubmit} className="flex flex-col gap-5">
          {formError ? (
            <Alert variant="destructive">
              <CircleAlert aria-hidden />
              <AlertTitle>登录失败</AlertTitle>
              <AlertDescription>{formError}</AlertDescription>
            </Alert>
          ) : null}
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
      )}
    </AuthShell>
  )
}