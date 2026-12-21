import { useState } from 'react'
import { useMutation } from '@tanstack/react-query'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { CheckCircle2, CircleAlert, KeyRound } from 'lucide-react'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Field, FieldDescription, FieldError, FieldGroup, FieldLabel } from '@/components/ui/field'
import { Input } from '@/components/ui/input'
import { Spinner } from '@/components/ui/spinner'
import { api } from '@/lib/api'
import { describeAuthError } from '@/features/auth/error-messages'
import { changePasswordSchema, type ChangePasswordValues } from '@/features/auth/schemas'

export function ChangePasswordCard() {
  const [formError, setFormError] = useState<string | null>(null)
  const [successMessage, setSuccessMessage] = useState<string | null>(null)

  const form = useForm<ChangePasswordValues>({
    resolver: zodResolver(changePasswordSchema),
    defaultValues: { oldPassword: '', newPassword: '', confirmPassword: '' },
  })

  const mutation = useMutation({
    mutationFn: (values: ChangePasswordValues) =>
      api.me.changePassword({ oldPassword: values.oldPassword, newPassword: values.newPassword }),
  })

  const onSubmit = form.handleSubmit(async (values) => {
    setFormError(null)
    setSuccessMessage(null)
    try {
      await mutation.mutateAsync(values)
      form.reset()
      setSuccessMessage('密码已更新，其他端的会话与刷新令牌已下线')
    } catch (error) {
      const message = describeAuthError(error)
      setFormError(message)
      if (typeof error === 'object' && error !== null && 'code' in error && error.code === 'A0105') {
        form.setError('oldPassword', { message: '原密码不正确' })
      }
    }
  })

  const { errors } = form.formState

  return (
    <Card className="shadow-xs lg:col-span-1">
      <CardHeader>
        <CardTitle className="flex items-center gap-2 text-sm">
          <KeyRound aria-hidden className="size-4 text-muted-foreground" />
          修改密码
        </CardTitle>
        <CardDescription>修改成功后，其他端的登录会话会被强制下线</CardDescription>
      </CardHeader>
      <CardContent>
        <form noValidate onSubmit={onSubmit} className="flex flex-col gap-4">
          {formError ? (
            <Alert variant="destructive">
              <CircleAlert aria-hidden />
              <AlertTitle>修改失败</AlertTitle>
              <AlertDescription>{formError}</AlertDescription>
            </Alert>
          ) : null}
          {successMessage ? (
            <Alert>
              <CheckCircle2 aria-hidden className="text-success" />
              <AlertTitle>修改成功</AlertTitle>
              <AlertDescription>{successMessage}</AlertDescription>
            </Alert>
          ) : null}
          <FieldGroup className="gap-3">
            <Field data-invalid={errors.oldPassword ? true : undefined}>
              <FieldLabel htmlFor="oldPassword">原密码</FieldLabel>
              <Input
                id="oldPassword"
                type="password"
                autoComplete="current-password"
                aria-invalid={errors.oldPassword ? true : undefined}
                {...form.register('oldPassword')}
              />
              <FieldError errors={[errors.oldPassword]} />
            </Field>
            <Field data-invalid={errors.newPassword ? true : undefined}>
              <FieldLabel htmlFor="newPassword">新密码</FieldLabel>
              <Input
                id="newPassword"
                type="password"
                autoComplete="new-password"
                aria-invalid={errors.newPassword ? true : undefined}
                {...form.register('newPassword')}
              />
              <FieldDescription>8–64 位，需包含字母和数字，不含空白</FieldDescription>
              <FieldError errors={[errors.newPassword]} />
            </Field>
            <Field data-invalid={errors.confirmPassword ? true : undefined}>
              <FieldLabel htmlFor="confirmPassword">确认新密码</FieldLabel>
              <Input
                id="confirmPassword"
                type="password"
                autoComplete="new-password"
                aria-invalid={errors.confirmPassword ? true : undefined}
                {...form.register('confirmPassword')}
              />
              <FieldError errors={[errors.confirmPassword]} />
            </Field>
          </FieldGroup>
          <div className="flex justify-end">
            <Button type="submit" disabled={mutation.isPending}>
              {mutation.isPending ? <Spinner data-icon="inline-start" /> : null}
              {mutation.isPending ? '提交中…' : '更新密码'}
            </Button>
          </div>
        </form>
      </CardContent>
    </Card>
  )
}