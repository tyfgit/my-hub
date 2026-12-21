import { useState, type FormEvent } from 'react'
import { RefreshCw, Search } from 'lucide-react'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Select, SelectContent, SelectGroup, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { Skeleton } from '@/components/ui/skeleton'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { Pagination } from '@/components/Pagination'
import { describeAuthError } from '@/features/auth/error-messages'
import {
  CLIENT_TYPE_LABEL,
  LOGIN_ACTION_LABEL,
  LOGIN_TYPE_LABEL,
  formatDateTime,
  labelOf,
} from '@/features/system/constants'
import { useLoginLogsQuery } from '../hooks/useLoginLogs'

const PAGE_SIZE = 20

const ACTIONS = ['LOGIN', 'LOGOUT', 'REGISTER', 'REFRESH', 'CHANGE_PASSWORD', 'ADMIN_CHANGE', 'BIND', 'UNBIND']

export function LoginLogsPage() {
  const [keywordInput, setKeywordInput] = useState('')
  const [keyword, setKeyword] = useState('')
  const [action, setAction] = useState('ALL')
  const [result, setResult] = useState('ALL')
  const [page, setPage] = useState(1)

  const query = useLoginLogsQuery({
    keyword: keyword || undefined,
    action: action === 'ALL' ? undefined : action,
    result: result === 'ALL' ? undefined : result,
    page,
    size: PAGE_SIZE,
  })

  const logs = query.data?.list ?? []
  const total = query.data?.total ?? 0

  const onSearch = (event: FormEvent) => {
    event.preventDefault()
    setPage(1)
    setKeyword(keywordInput.trim())
  }

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-col gap-1">
        <h2 className="text-lg font-semibold tracking-tight">登录日志</h2>
        <p className="text-sm text-muted-foreground">登录、登出、令牌续期与后台变更审计记录（按时间倒序）</p>
      </div>

      <Card className="shadow-xs">
        <CardHeader className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <form onSubmit={onSearch} className="flex flex-1 flex-wrap items-center gap-2">
            <div className="relative w-full max-w-xs">
              <Search
                aria-hidden
                className="pointer-events-none absolute top-1/2 left-2.5 size-3.5 -translate-y-1/2 text-muted-foreground"
              />
              <Input
                value={keywordInput}
                onChange={(e) => setKeywordInput(e.target.value)}
                placeholder="按用户名或详情关键字搜索"
                className="h-8 pl-8 text-sm"
              />
            </div>
            <Select
              value={action}
              onValueChange={(value) => {
                setAction(value)
                setPage(1)
              }}
            >
              <SelectTrigger className="h-8 w-36 text-sm">
                <SelectValue placeholder="全部动作" />
              </SelectTrigger>
              <SelectContent>
                <SelectGroup>
                  <SelectItem value="ALL">全部动作</SelectItem>
                  {ACTIONS.map((item) => (
                    <SelectItem key={item} value={item}>
                      {LOGIN_ACTION_LABEL[item] ?? item}
                    </SelectItem>
                  ))}
                </SelectGroup>
              </SelectContent>
            </Select>
            <Select
              value={result}
              onValueChange={(value) => {
                setResult(value)
                setPage(1)
              }}
            >
              <SelectTrigger className="h-8 w-28 text-sm">
                <SelectValue placeholder="全部结果" />
              </SelectTrigger>
              <SelectContent>
                <SelectGroup>
                  <SelectItem value="ALL">全部结果</SelectItem>
                  <SelectItem value="SUCCESS">成功</SelectItem>
                  <SelectItem value="FAILURE">失败</SelectItem>
                </SelectGroup>
              </SelectContent>
            </Select>
            <Button type="submit" variant="outline" size="sm">
              <Search data-icon="inline-start" />
              搜索
            </Button>
          </form>
          <Button
            variant="ghost"
            size="sm"
            onClick={() => void query.refetch()}
            disabled={query.isFetching}
          >
            <RefreshCw data-icon="inline-start" />
            刷新
          </Button>
        </CardHeader>
        <CardContent className="flex flex-col gap-3">
          {query.isError ? (
            <Alert variant="destructive">
              <AlertTitle>日志加载失败</AlertTitle>
              <AlertDescription>{describeAuthError(query.error)}</AlertDescription>
            </Alert>
          ) : query.isPending ? (
            <div className="flex flex-col gap-2">
              {Array.from({ length: 6 }).map((_, i) => (
                <Skeleton key={i} className="h-8 w-full" />
              ))}
            </div>
          ) : logs.length === 0 ? (
            <p className="py-6 text-center text-sm text-muted-foreground">暂无符合条件的日志</p>
          ) : (
            <div className="overflow-x-auto">
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead>时间</TableHead>
                    <TableHead>用户</TableHead>
                    <TableHead>动作</TableHead>
                    <TableHead>方式 / 对象</TableHead>
                    <TableHead>客户端</TableHead>
                    <TableHead>IP</TableHead>
                    <TableHead>结果</TableHead>
                    <TableHead>详情</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {logs.map((log) => (
                    <TableRow key={log.id}>
                      <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                        {formatDateTime(log.createdAt)}
                      </TableCell>
                      <TableCell className="text-sm">{log.usernameMasked || '—'}</TableCell>
                      <TableCell>
                        <Badge variant="outline" className="text-xs font-normal">
                          {labelOf(LOGIN_ACTION_LABEL, log.action)}
                        </Badge>
                      </TableCell>
                      <TableCell className="text-xs text-muted-foreground">
                        {log.action === 'ADMIN_CHANGE'
                          ? `${log.loginType || '—'}`
                          : labelOf(LOGIN_TYPE_LABEL, log.loginType)}
                      </TableCell>
                      <TableCell className="text-xs text-muted-foreground">
                        {labelOf(CLIENT_TYPE_LABEL, log.clientType)}
                      </TableCell>
                      <TableCell className="font-mono text-xs">{log.ip || '—'}</TableCell>
                      <TableCell>
                        <Badge variant={log.result === 'SUCCESS' ? 'secondary' : 'destructive'}>
                          {log.result === 'SUCCESS' ? '成功' : log.result === 'FAILURE' ? '失败' : log.result || '—'}
                        </Badge>
                      </TableCell>
                      <TableCell className="max-w-64 truncate text-xs text-muted-foreground" title={log.detail ?? ''}>
                        {log.failureCode ? `[${log.failureCode}] ` : ''}
                        {log.detail || '—'}
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </div>
          )}
          {!query.isPending && !query.isError && (
            <Pagination page={page} size={PAGE_SIZE} total={total} onPageChange={setPage} />
          )}
        </CardContent>
      </Card>
    </div>
  )
}