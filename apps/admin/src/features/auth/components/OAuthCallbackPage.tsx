import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from '@tanstack/react-router'
import { CircleAlert } from 'lucide-react'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Spinner } from '@/components/ui/spinner'
import { describeAuthError } from '../error-messages'
import { useAuth } from '../hooks/useAuth'
import { clearPendingOAuth, readPendingOAuth } from '../oauth'
import { AuthShell } from './AuthShell'

/** 第三方 OAuth 回调页：校验 state 后调用后端完成登录并跳转概览 */
export function OAuthCallbackPage() {
  const auth = useAuth()
  const navigate = useNavigate()
  const [error, setError] = useState<string | null>(null)
  const startedRef = useRef(false)

  useEffect(() => {
    if (startedRef.current) return
    startedRef.current = true
    const params = new URLSearchParams(window.location.search)
    const code = params.get('code')
    const state = params.get('state')
    const pending = readPendingOAuth()
    clearPendingOAuth()
    if (!code || !state) {
      setError('授权回调缺少必要参数，请重新发起登录')
      return
    }
    if (!pending || pending.state !== state) {
      setError('授权请求已失效或与当前会话不匹配，请重新发起登录')
      return
    }
    void (async () => {
      try {
        await auth.loginByOAuth(pending.provider, code, state)
        await navigate({ to: '/', replace: true })
      } catch (err) {
        setError(describeAuthError(err))
      }
    })()
  }, [auth, navigate])

  return (
    <AuthShell title="第三方登录" description="正在完成授权登录…">
      {error ? (
        <div className="flex flex-col gap-4">
          <Alert variant="destructive">
            <CircleAlert aria-hidden />
            <AlertTitle>登录失败</AlertTitle>
            <AlertDescription>{error}</AlertDescription>
          </Alert>
          <Link to="/login" className="text-sm font-medium text-primary underline-offset-4 hover:underline">
            返回登录页
          </Link>
        </div>
      ) : (
        <div className="flex items-center justify-center gap-2 py-6 text-sm text-muted-foreground">
          <Spinner data-icon="inline-start" />
          正在验证授权并登录…
        </div>
      )}
    </AuthShell>
  )
}