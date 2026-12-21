import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { Link } from '@tanstack/react-router'
import { CircleAlert } from 'lucide-react'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Field, FieldDescription, FieldError, FieldGroup, FieldLabel } from '@/components/ui/field'
import { Input } from '@/components/ui/input'
import { Spinner } from '@/components/ui/spinner'
import { describeAuthError } from '../error-messages'
import { useAuth } from '../hooks/useAuth'
import { isProviderEnabled, useAuthProviders } from '../hooks/useAuthProviders'
import { registerSchema, type RegisterValues } from '../schemas'
import { AuthShell } from './AuthShell'

export function RegisterPage() {
  const auth = useAuth()
  const providersQuery = useAuthProviders()
  const [formError, setFormError] = useState<string | null>(null)

  const form = useForm<RegisterValues>({
    resolver: zodResolver(registerSchema),
    defaultValues: { username: '', nickname: '', password: '', confirmPassword: '' },
  })

  const registerMutation = useMutation({
    mutationFn: (values: RegisterValues) =>
      auth.register({
        username: values.username,
        password: values.password,
        nickname: values.nickname?.trim() ? values.nickname.trim() : undefined,
      }),
  })

  const onSubmit = form.handleSubmit(async (values) => {
    setFormError(null)
    try {
      await registerMutation.mutateAsync(values)
    } catch (error) {
      setFormError(describeAuthError(error))
    }
  })

  const { errors } = form.formState
  const passwordEnabled = isProviderEnabled(providersQuery.data, 'password')
  const registerEnabled = providersQuery.data?.registerEnabled === true

  return (
    <AuthShell
      title="创建账号"
      description="注册成功后将自动登录后台管理控制台"
      footer={
        <p className="text-xs text-muted-foreground">
          已有账号？
          <Link to="/login" className="font-medium text-primary underline-offset-4 hover:underline">
            返回登录
          </Link>
        </p>
      }
    >
      {providersQuery.isPending ? (
        <div className="flex items-center justify-center gap-2 py-6 text-sm text-muted-foreground">
          <Spinner data-icon="inline-start" />
          正在加载注册配置…
        </div>
      ) : providersQuery.isError ? (
        <Alert variant="destructive">
          <CircleAlert aria-hidden />
          <AlertTitle>注册配置加载失败</AlertTitle>
          <AlertDescription>{describeAuthError(providersQuery.error)}</AlertDescription>
        </Alert>
      ) : !registerEnabled || !passwordEnabled ? (
        <Alert>
          <CircleAlert aria-hidden />
          <AlertTitle>当前未开放注册</AlertTitle>
          <AlertDescription>请联系管理员，或在登录页使用已有账号登录。</AlertDescription>
        </Alert>
      ) : (
        <form noValidate onSubmit={onSubmit} className="flex flex-col gap-5">
          {formError ? (
            <Alert variant="destructive">
              <CircleAlert aria-hidden />
              <AlertTitle>注册失败</AlertTitle>
              <AlertDescription>{formError}</AlertDescription>
            </Alert>
          ) : null}
          <FieldGroup className="gap-4">
            <Field data-invalid={errors.username ? true : undefined}>
              <FieldLabel htmlFor="username">用户名</FieldLabel>
              <Input
                id="username"
                className="h-9"
                autoComplete="username"
                autoFocus
                placeholder="4–32 位小写字母、数字或下划线"
                aria-invalid={errors.username ? true : undefined}
                {...form.register('username')}
              />
              <FieldError errors={[errors.username]} />
            </Field>
            <Field data-invalid={errors.nickname ? true : undefined}>
              <FieldLabel htmlFor="nickname">昵称（可选）</FieldLabel>
              <Input
                id="nickname"
                className="h-9"
                autoComplete="nickname"
                placeholder="默认与用户名相同"
                aria-invalid={errors.nickname ? true : undefined}
                {...form.register('nickname')}
              />
              <FieldError errors={[errors.nickname]} />
            </Field>
            <Field data-invalid={errors.password ? true : undefined}>
              <FieldLabel htmlFor="password">密码</FieldLabel>
              <Input
                id="password"
                type="password"
                className="h-9"
                autoComplete="new-password"
                placeholder="请输入密码"
                aria-invalid={errors.password ? true : undefined}
                {...form.register('password')}
              />
              <FieldDescription>8–64 位，需同时包含字母和数字，不含空白字符</FieldDescription>
              <FieldError errors={[errors.password]} />
            </Field>
            <Field data-invalid={errors.confirmPassword ? true : undefined}>
              <FieldLabel htmlFor="confirmPassword">确认密码</FieldLabel>
              <Input
                id="confirmPassword"
                type="password"
                className="h-9"
                autoComplete="new-password"
                placeholder="请再次输入密码"
                aria-invalid={errors.confirmPassword ? true : undefined}
                {...form.register('confirmPassword')}
              />
              <FieldError errors={[errors.confirmPassword]} />
            </Field>
          </FieldGroup>
          <Button type="submit" size="lg" className="h-9 w-full" disabled={registerMutation.isPending}>
            {registerMutation.isPending ? <Spinner data-icon="inline-start" /> : null}
            {registerMutation.isPending ? '注册中…' : '创建账号并登录'}
          </Button>
        </form>
      )}
    </AuthShell>
  )
}