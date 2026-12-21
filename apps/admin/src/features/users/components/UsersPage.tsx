import { useState, type FormEvent } from 'react'
import { Plus, RefreshCw, Search } from 'lucide-react'
import { toast } from 'sonner'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader } from '@/components/ui/card'
import { Checkbox } from '@/components/ui/checkbox'
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog'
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
import { Field, FieldGroup, FieldLabel } from '@/components/ui/field'
import { Input } from '@/components/ui/input'
import { Select, SelectContent, SelectGroup, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { Skeleton } from '@/components/ui/skeleton'
import { Spinner } from '@/components/ui/spinner'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { Pagination } from '@/components/Pagination'
import { useAuth } from '@/features/auth/hooks/useAuth'
import { describeAuthError } from '@/features/auth/error-messages'
import { formatDateTime } from '@/features/system/constants'
import type { UserAdminResponse } from '@/lib/api'
import {
  useAssignUserRoles,
  useCreateUser,
  useDeleteUser,
  useKickUser,
  useRoleOptionsQuery,
  useUpdateUser,
  useUpdateUserStatus,
  useUsersQuery,
} from '../hooks/useUsers'

const PAGE_SIZE = 10

export function UsersPage() {
  const auth = useAuth()
  const can = (code: string) => auth.permissions.includes(code)
  const [keywordInput, setKeywordInput] = useState('')
  const [keyword, setKeyword] = useState('')
  const [status, setStatus] = useState('ALL')
  const [page, setPage] = useState(1)

  const query = useUsersQuery({
    keyword: keyword || undefined,
    status: status === 'ALL' ? undefined : status,
    page,
    size: PAGE_SIZE,
  })
  const roleOptions = useRoleOptionsQuery()

  const [createOpen, setCreateOpen] = useState(false)
  const [editing, setEditing] = useState<UserAdminResponse | null>(null)
  const [assigning, setAssigning] = useState<UserAdminResponse | null>(null)
  const [deleting, setDeleting] = useState<UserAdminResponse | null>(null)

  const users = query.data?.list ?? []
  const total = query.data?.total ?? 0
  const selfId = auth.user?.id

  const onSearch = (event: FormEvent) => {
    event.preventDefault()
    setPage(1)
    setKeyword(keywordInput.trim())
  }

  const invalidate = () => void query.refetch()

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div className="flex flex-col gap-1">
          <h2 className="text-lg font-semibold tracking-tight">用户管理</h2>
          <p className="text-sm text-muted-foreground">管理后台账号、状态与角色分配；权限变更即时生效</p>
        </div>
        {can('system:user:create') && (
          <Button size="sm" onClick={() => setCreateOpen(true)}>
            <Plus data-icon="inline-start" />
            新建用户
          </Button>
        )}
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
                placeholder="按用户名或昵称搜索"
                className="h-8 pl-8 text-sm"
              />
            </div>
            <Select
              value={status}
              onValueChange={(value) => {
                setStatus(value)
                setPage(1)
              }}
            >
              <SelectTrigger className="h-8 w-32 text-sm">
                <SelectValue placeholder="全部状态" />
              </SelectTrigger>
              <SelectContent>
                <SelectGroup>
                  <SelectItem value="ALL">全部状态</SelectItem>
                  <SelectItem value="NORMAL">正常</SelectItem>
                  <SelectItem value="DISABLED">已禁用</SelectItem>
                </SelectGroup>
              </SelectContent>
            </Select>
            <Button type="submit" variant="outline" size="sm">
              <Search data-icon="inline-start" />
              搜索
            </Button>
          </form>
          <Button variant="ghost" size="sm" onClick={invalidate} disabled={query.isFetching}>
            <RefreshCw data-icon="inline-start" />
            刷新
          </Button>
        </CardHeader>
        <CardContent className="flex flex-col gap-3">
          {query.isError ? (
            <Alert variant="destructive">
              <AlertTitle>用户列表加载失败</AlertTitle>
              <AlertDescription>{describeAuthError(query.error)}</AlertDescription>
            </Alert>
          ) : query.isPending ? (
            <div className="flex flex-col gap-2">
              {Array.from({ length: 5 }).map((_, i) => (
                <Skeleton key={i} className="h-9 w-full" />
              ))}
            </div>
          ) : users.length === 0 ? (
            <p className="py-6 text-center text-sm text-muted-foreground">没有符合条件的用户</p>
          ) : (
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>账号</TableHead>
                  <TableHead>角色</TableHead>
                  <TableHead>状态</TableHead>
                  <TableHead>最近登录</TableHead>
                  <TableHead>创建时间</TableHead>
                  <TableHead className="text-right">操作</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {users.map((user) => {
                  const isSelf = user.id === selfId
                  const disabled = user.status !== 'NORMAL'
                  const roles = user.roles ?? []
                  return (
                    <TableRow key={user.id}>
                      <TableCell>
                        <div className="flex flex-col leading-tight">
                          <span className="font-medium">{user.username || '—'}</span>
                          <span className="text-xs text-muted-foreground">{user.nickname || '—'}</span>
                        </div>
                      </TableCell>
                      <TableCell>
                        {roles.length > 0 ? (
                          <div className="flex flex-wrap gap-1">
                            {roles.map((role) => (
                              <Badge key={role.id} variant="outline" className="text-xs font-normal">
                                {role.name}
                                {role.enabled === false ? '（停用）' : ''}
                              </Badge>
                            ))}
                          </div>
                        ) : (
                          <span className="text-xs text-muted-foreground">未分配</span>
                        )}
                      </TableCell>
                      <TableCell>
                        <Badge variant={disabled ? 'destructive' : 'secondary'}>
                          {disabled ? '已禁用' : '正常'}
                        </Badge>
                      </TableCell>
                      <TableCell className="text-xs text-muted-foreground">
                        {formatDateTime(user.lastLoginAt)}
                      </TableCell>
                      <TableCell className="text-xs text-muted-foreground">
                        {formatDateTime(user.createdAt)}
                      </TableCell>
                      <TableCell>
                        <div className="flex flex-wrap items-center justify-end gap-1">
                          {can('system:user:update') && (
                            <>
                              <Button variant="ghost" size="xs" onClick={() => setEditing(user)}>
                                编辑
                              </Button>
                              <Button variant="ghost" size="xs" onClick={() => setAssigning(user)}>
                                分配角色
                              </Button>
                              <ToggleStatusButton
                                user={user}
                                disabled={isSelf || disabled}
                                title={isSelf ? '不能禁用当前登录账号' : undefined}
                              />
                            </>
                          )}
                          {can('system:user:kick') && (
                            <KickUserButton user={user} onDone={invalidate} />
                          )}
                          {can('system:user:delete') && (
                            <Button
                              variant="ghost"
                              size="xs"
                              className="text-destructive hover:text-destructive"
                              disabled={isSelf}
                              title={isSelf ? '不能删除当前登录账号' : undefined}
                              onClick={() => setDeleting(user)}
                            >
                              删除
                            </Button>
                          )}
                        </div>
                      </TableCell>
                    </TableRow>
                  )
                })}
              </TableBody>
            </Table>
          )}
          {!query.isPending && !query.isError && (
            <Pagination page={page} size={PAGE_SIZE} total={total} onPageChange={setPage} />
          )}
        </CardContent>
      </Card>

      {createOpen && (
        <CreateUserDialog
          open={createOpen}
          onOpenChange={setCreateOpen}
          onCreated={invalidate}
          roleOptions={roleOptions.data ?? []}
        />
      )}
      {editing && (
        <EditUserDialog
          user={editing}
          onClose={() => setEditing(null)}
          onSaved={invalidate}
        />
      )}
      {assigning && (
        <AssignRolesDialog
          user={assigning}
          onClose={() => setAssigning(null)}
          onSaved={invalidate}
          roleOptions={roleOptions.data ?? []}
        />
      )}
      <AlertDialog open={deleting !== null} onOpenChange={(open) => !open && setDeleting(null)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>删除用户</AlertDialogTitle>
            <AlertDialogDescription>
              将逻辑删除账号「{deleting?.username}」并解除其全部角色、吊销全部会话，此操作不可恢复。
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>取消</AlertDialogCancel>
            <DeleteUserConfirm user={deleting} onDone={() => { setDeleting(null); invalidate() }} />
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  )
}

function ToggleStatusButton({ user, disabled, title }: { user: UserAdminResponse; disabled: boolean; title?: string }) {
  const mutation = useUpdateUserStatus()
  const nextStatus = user.status === 'NORMAL' ? 'DISABLED' : 'NORMAL'
  const handleClick = () => {
    if (!user.id) return
    mutation.mutate(
      { id: user.id, status: nextStatus },
      {
        onSuccess: () => {
          toast.success(nextStatus === 'DISABLED' ? '已禁用并强制下线' : '已启用')
        },
        onError: (error) => toast.error(describeAuthError(error)),
      },
    )
  }
  return (
    <Button variant="ghost" size="xs" disabled={disabled || mutation.isPending} title={title} onClick={handleClick}>
      {mutation.isPending && <Spinner data-icon="inline-start" />}
      {nextStatus === 'DISABLED' ? '禁用' : '启用'}
    </Button>
  )
}

function KickUserButton({ user, onDone }: { user: UserAdminResponse; onDone: () => void }) {
  const mutation = useKickUser()
  const [confirmOpen, setConfirmOpen] = useState(false)
  return (
    <>
      <Button variant="ghost" size="xs" onClick={() => setConfirmOpen(true)}>
        强制下线
      </Button>
      <AlertDialog open={confirmOpen} onOpenChange={setConfirmOpen}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>强制下线</AlertDialogTitle>
            <AlertDialogDescription>
              将立即清除「{user.username}」在全部端的登录会话，用户需重新登录。
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>取消</AlertDialogCancel>
            <AlertDialogAction
              disabled={mutation.isPending}
              onClick={(e) => {
                e.preventDefault()
                if (!user.id) return
                mutation.mutate(user.id, {
                  onSuccess: () => {
                    toast.success('已强制下线')
                    setConfirmOpen(false)
                    onDone()
                  },
                  onError: (error) => toast.error(describeAuthError(error)),
                })
              }}
            >
              确认下线
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </>
  )
}

function DeleteUserConfirm({ user, onDone }: { user: UserAdminResponse | null; onDone: () => void }) {
  const mutation = useDeleteUser()
  return (
    <AlertDialogAction
      variant="destructive"
      disabled={mutation.isPending || !user?.id}
      onClick={(e) => {
        e.preventDefault()
        if (!user?.id) return
        mutation.mutate(user.id, {
          onSuccess: () => {
            toast.success('用户已删除')
            onDone()
          },
          onError: (error) => toast.error(describeAuthError(error)),
        })
      }}
    >
      确认删除
    </AlertDialogAction>
  )
}

function CreateUserDialog({
  open,
  onOpenChange,
  onCreated,
  roleOptions,
}: {
  open: boolean
  onOpenChange: (open: boolean) => void
  onCreated: () => void
  roleOptions: { id?: string; code?: string; name?: string; enabled?: boolean }[]
}) {
  const mutation = useCreateUser()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [nickname, setNickname] = useState('')
  const [roleIds, setRoleIds] = useState<string[]>([])

  const toggleRole = (id: string | undefined, checked: boolean) => {
    if (!id) return
    setRoleIds((prev) => (checked ? [...prev, id] : prev.filter((item) => item !== id)))
  }

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault()
    mutation.mutate(
      {
        username: username.trim(),
        password,
        nickname: nickname.trim() || undefined,
        roleIds,
      },
      {
        onSuccess: () => {
          toast.success('用户已创建')
          onOpenChange(false)
          onCreated()
        },
        onError: (error) => toast.error(describeAuthError(error)),
      },
    )
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-md">
        <DialogHeader>
          <DialogTitle>新建用户</DialogTitle>
          <DialogDescription>密码需 8–64 位且同时包含字母与数字</DialogDescription>
        </DialogHeader>
        <form onSubmit={handleSubmit} className="flex flex-col gap-4">
          <FieldGroup>
            <Field>
              <FieldLabel htmlFor="create-username">用户名</FieldLabel>
              <Input
                id="create-username"
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                placeholder="3–32 位小写字母、数字、下划线"
                required
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="create-password">初始密码</FieldLabel>
              <Input
                id="create-password"
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                required
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="create-nickname">昵称（可选）</FieldLabel>
              <Input
                id="create-nickname"
                value={nickname}
                onChange={(e) => setNickname(e.target.value)}
                placeholder="默认同用户名"
              />
            </Field>
            <Field>
              <FieldLabel>角色</FieldLabel>
              <div className="flex flex-wrap gap-3">
                {roleOptions.map((role) => (
                  <label key={role.id} className="flex items-center gap-1.5 text-sm">
                    <Checkbox
                      checked={roleIds.includes(role.id ?? '')}
                      onCheckedChange={(checked) => toggleRole(role.id, checked === true)}
                    />
                    {role.name}
                  </label>
                ))}
              </div>
            </Field>
          </FieldGroup>
          <DialogFooter>
            <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
              取消
            </Button>
            <Button type="submit" disabled={mutation.isPending}>
              {mutation.isPending && <Spinner data-icon="inline-start" />}
              创建
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}

function EditUserDialog({
  user,
  onClose,
  onSaved,
}: {
  user: UserAdminResponse
  onClose: () => void
  onSaved: () => void
}) {
  const mutation = useUpdateUser()
  const [nickname, setNickname] = useState(user.nickname ?? '')
  const [avatarUrl, setAvatarUrl] = useState(user.avatarUrl ?? '')

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault()
    if (!user.id) return
    mutation.mutate(
      { id: user.id, body: { nickname: nickname.trim(), avatarUrl: avatarUrl.trim() || undefined } },
      {
        onSuccess: () => {
          toast.success('用户资料已更新')
          onSaved()
          onClose()
        },
        onError: (error) => toast.error(describeAuthError(error)),
      },
    )
  }

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="sm:max-w-md">
        <DialogHeader>
          <DialogTitle>编辑用户</DialogTitle>
          <DialogDescription>@{user.username}</DialogDescription>
        </DialogHeader>
        <form onSubmit={handleSubmit} className="flex flex-col gap-4">
          <FieldGroup>
            <Field>
              <FieldLabel htmlFor="edit-nickname">昵称</FieldLabel>
              <Input
                id="edit-nickname"
                value={nickname}
                onChange={(e) => setNickname(e.target.value)}
                required
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="edit-avatar">头像地址（可选）</FieldLabel>
              <Input
                id="edit-avatar"
                value={avatarUrl}
                onChange={(e) => setAvatarUrl(e.target.value)}
                placeholder="https://..."
              />
            </Field>
          </FieldGroup>
          <DialogFooter>
            <Button type="button" variant="outline" onClick={onClose}>
              取消
            </Button>
            <Button type="submit" disabled={mutation.isPending}>
              {mutation.isPending && <Spinner data-icon="inline-start" />}
              保存
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}

function AssignRolesDialog({
  user,
  onClose,
  onSaved,
  roleOptions,
}: {
  user: UserAdminResponse
  onClose: () => void
  onSaved: () => void
  roleOptions: { id?: string; code?: string; name?: string; enabled?: boolean }[]
}) {
  const mutation = useAssignUserRoles()
  const [roleIds, setRoleIds] = useState<string[]>(
    (user.roles ?? []).map((role) => role.id).filter((id): id is string => Boolean(id)),
  )

  const toggleRole = (id: string | undefined, checked: boolean) => {
    if (!id) return
    setRoleIds((prev) => (checked ? [...prev, id] : prev.filter((item) => item !== id)))
  }

  const handleSubmit = () => {
    if (!user.id) return
    mutation.mutate(
      { id: user.id, roleIds },
      {
        onSuccess: () => {
          toast.success('角色已更新，权限即时生效')
          onSaved()
          onClose()
        },
        onError: (error) => toast.error(describeAuthError(error)),
      },
    )
  }

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="sm:max-w-md">
        <DialogHeader>
          <DialogTitle>分配角色</DialogTitle>
          <DialogDescription>为「{user.username}」选择角色（多角色权限取并集）</DialogDescription>
        </DialogHeader>
        <div className="flex flex-wrap gap-3">
          {roleOptions.map((role) => (
            <label key={role.id} className="flex items-center gap-1.5 text-sm">
              <Checkbox
                checked={roleIds.includes(role.id ?? '')}
                onCheckedChange={(checked) => toggleRole(role.id, checked === true)}
              />
              {role.name}
            </label>
          ))}
          {roleOptions.length === 0 && <p className="text-sm text-muted-foreground">暂无可分配角色</p>}
        </div>
        <DialogFooter>
          <Button type="button" variant="outline" onClick={onClose}>
            取消
          </Button>
          <Button type="button" onClick={handleSubmit} disabled={mutation.isPending}>
            {mutation.isPending && <Spinner data-icon="inline-start" />}
            保存
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}