import { useState, type FormEvent } from 'react'
import { KeyRound, Plus, RefreshCw, Search } from 'lucide-react'
import { toast } from 'sonner'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader } from '@/components/ui/card'
import { Checkbox } from '@/components/ui/checkbox'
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
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog'
import { Field, FieldGroup, FieldLabel } from '@/components/ui/field'
import { Input } from '@/components/ui/input'
import { Select, SelectContent, SelectGroup, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetFooter,
  SheetHeader,
  SheetTitle,
} from '@/components/ui/sheet'
import { Skeleton } from '@/components/ui/skeleton'
import { Spinner } from '@/components/ui/spinner'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { Textarea } from '@/components/ui/textarea'
import { Pagination } from '@/components/Pagination'
import { useAuth } from '@/features/auth/hooks/useAuth'
import { describeAuthError } from '@/features/auth/error-messages'
import { collectSubtreeIds } from '@/features/permissions/utils'
import { dataScopeLabel, formatDateTime } from '@/features/system/constants'
import type { PermissionNodeResponse, RoleAdminResponse } from '@/lib/api'
import {
  useAssignPermissions,
  useCreateRole,
  useDeleteRole,
  usePermissionTreeQuery,
  useRoleDetailQuery,
  useRolesQuery,
  useUpdateRole,
} from '../hooks/useRoles'

const PAGE_SIZE = 10

export function RolesPage() {
  const auth = useAuth()
  const can = (code: string) => auth.permissions.includes(code)
  const [keywordInput, setKeywordInput] = useState('')
  const [keyword, setKeyword] = useState('')
  const [status, setStatus] = useState('ALL')
  const [page, setPage] = useState(1)

  const query = useRolesQuery({
    keyword: keyword || undefined,
    status: status === 'ALL' ? undefined : status,
    page,
    size: PAGE_SIZE,
  })

  const [createOpen, setCreateOpen] = useState(false)
  const [editing, setEditing] = useState<RoleAdminResponse | null>(null)
  const [assigning, setAssigning] = useState<RoleAdminResponse | null>(null)
  const [deleting, setDeleting] = useState<RoleAdminResponse | null>(null)

  const roles = query.data?.list ?? []
  const total = query.data?.total ?? 0

  const invalidate = () => void query.refetch()

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div className="flex flex-col gap-1">
          <h2 className="text-lg font-semibold tracking-tight">角色管理</h2>
          <p className="text-sm text-muted-foreground">角色集合权限，用户通过角色获得权限（多角色取并集）</p>
        </div>
        {can('system:role:create') && (
          <Button size="sm" onClick={() => setCreateOpen(true)}>
            <Plus data-icon="inline-start" />
            新建角色
          </Button>
        )}
      </div>

      <Card className="shadow-xs">
        <CardHeader className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <form
            onSubmit={(e) => {
              e.preventDefault()
              setPage(1)
              setKeyword(keywordInput.trim())
            }}
            className="flex flex-1 flex-wrap items-center gap-2"
          >
            <div className="relative w-full max-w-xs">
              <Search
                aria-hidden
                className="pointer-events-none absolute top-1/2 left-2.5 size-3.5 -translate-y-1/2 text-muted-foreground"
              />
              <Input
                value={keywordInput}
                onChange={(e) => setKeywordInput(e.target.value)}
                placeholder="按角色名称或编码搜索"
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
                  <SelectItem value="NORMAL">启用</SelectItem>
                  <SelectItem value="DISABLED">停用</SelectItem>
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
              <AlertTitle>角色列表加载失败</AlertTitle>
              <AlertDescription>{describeAuthError(query.error)}</AlertDescription>
            </Alert>
          ) : query.isPending ? (
            <div className="flex flex-col gap-2">
              {Array.from({ length: 4 }).map((_, i) => (
                <Skeleton key={i} className="h-9 w-full" />
              ))}
            </div>
          ) : roles.length === 0 ? (
            <p className="py-6 text-center text-sm text-muted-foreground">没有符合条件的角色</p>
          ) : (
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>角色</TableHead>
                  <TableHead>数据范围</TableHead>
                  <TableHead>状态</TableHead>
                  <TableHead className="text-right">用户数</TableHead>
                  <TableHead>创建时间</TableHead>
                  <TableHead className="text-right">操作</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {roles.map((role) => (
                  <TableRow key={role.id}>
                    <TableCell>
                      <div className="flex items-center gap-2">
                        <div className="flex flex-col leading-tight">
                          <span className="font-medium">{role.name}</span>
                          <span className="font-mono text-xs text-muted-foreground">{role.code}</span>
                        </div>
                        {role.builtin && <Badge variant="secondary">内置</Badge>}
                      </div>
                    </TableCell>
                    <TableCell className="text-sm">{dataScopeLabel(role.dataScope)}</TableCell>
                    <TableCell>
                      <Badge variant={role.enabled ? 'secondary' : 'destructive'}>
                        {role.enabled ? '启用' : '停用'}
                      </Badge>
                    </TableCell>
                    <TableCell className="text-right text-sm tabular-nums">{role.userCount ?? 0}</TableCell>
                    <TableCell className="text-xs text-muted-foreground">
                      {formatDateTime(role.createdAt)}
                    </TableCell>
                    <TableCell>
                      <div className="flex flex-wrap justify-end gap-1">
                        {can('system:role:assign') && (
                          <Button
                            variant="ghost"
                            size="xs"
                            disabled={role.builtin}
                            title={role.builtin ? '内置角色不可修改授权' : undefined}
                            onClick={() => setAssigning(role)}
                          >
                            <KeyRound data-icon="inline-start" />
                            授权
                          </Button>
                        )}
                        {can('system:role:update') && (
                          <Button
                            variant="ghost"
                            size="xs"
                            disabled={role.builtin}
                            title={role.builtin ? '内置角色不可编辑' : undefined}
                            onClick={() => setEditing(role)}
                          >
                            编辑
                          </Button>
                        )}
                        {can('system:role:delete') && (
                          <Button
                            variant="ghost"
                            size="xs"
                            className="text-destructive hover:text-destructive"
                            disabled={role.builtin || (role.userCount ?? 0) > 0}
                            title={
                              role.builtin
                                ? '内置角色不可删除'
                                : (role.userCount ?? 0) > 0
                                  ? '仍有用户引用该角色'
                                  : undefined
                            }
                            onClick={() => setDeleting(role)}
                          >
                            删除
                          </Button>
                        )}
                      </div>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          )}
          {!query.isPending && !query.isError && (
            <Pagination page={page} size={PAGE_SIZE} total={total} onPageChange={setPage} />
          )}
        </CardContent>
      </Card>

      {createOpen && <CreateRoleDialog open={createOpen} onOpenChange={setCreateOpen} onCreated={invalidate} />}
      {editing && <EditRoleDialog role={editing} onClose={() => setEditing(null)} onSaved={invalidate} />}
      {assigning?.id && (
        <AssignPermissionsSheet roleId={assigning.id} roleName={assigning.name ?? ''} onClose={() => setAssigning(null)} />
      )}

      <AlertDialog open={deleting !== null} onOpenChange={(open) => !open && setDeleting(null)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>删除角色</AlertDialogTitle>
            <AlertDialogDescription>
              将删除角色「{deleting?.name}」及其全部授权关系，此操作不可恢复。
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>取消</AlertDialogCancel>
            <DeleteRoleConfirm
              role={deleting}
              onDone={() => {
                setDeleting(null)
                invalidate()
              }}
            />
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  )
}

function DeleteRoleConfirm({ role, onDone }: { role: RoleAdminResponse | null; onDone: () => void }) {
  const mutation = useDeleteRole()
  return (
    <AlertDialogAction
      variant="destructive"
      disabled={mutation.isPending || !role?.id}
      onClick={(e) => {
        e.preventDefault()
        if (!role?.id) return
        mutation.mutate(role.id, {
          onSuccess: () => {
            toast.success('角色已删除')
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

function CreateRoleDialog({
  open,
  onOpenChange,
  onCreated,
}: {
  open: boolean
  onOpenChange: (open: boolean) => void
  onCreated: () => void
}) {
  const mutation = useCreateRole()
  const [code, setCode] = useState('')
  const [name, setName] = useState('')
  const [dataScope, setDataScope] = useState('1')
  const [remark, setRemark] = useState('')

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault()
    mutation.mutate(
      {
        code: code.trim().toUpperCase(),
        name: name.trim(),
        dataScope: Number(dataScope),
        remark: remark.trim() || undefined,
      },
      {
        onSuccess: () => {
          toast.success('角色已创建')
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
          <DialogTitle>新建角色</DialogTitle>
          <DialogDescription>角色编码创建后不可修改，建议使用大写字母与下划线</DialogDescription>
        </DialogHeader>
        <form onSubmit={handleSubmit} className="flex flex-col gap-4">
          <FieldGroup>
            <Field>
              <FieldLabel htmlFor="role-code">角色编码</FieldLabel>
              <Input
                id="role-code"
                value={code}
                onChange={(e) => setCode(e.target.value)}
                placeholder="如 OPS、CONTENT_EDITOR"
                required
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="role-name">角色名称</FieldLabel>
              <Input id="role-name" value={name} onChange={(e) => setName(e.target.value)} required />
            </Field>
            <Field>
              <FieldLabel>数据范围</FieldLabel>
              <Select value={dataScope} onValueChange={setDataScope}>
                <SelectTrigger className="w-full">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectGroup>
                    <SelectItem value="1">全部数据</SelectItem>
                    <SelectItem value="2">本部门及以下</SelectItem>
                    <SelectItem value="3">本部门</SelectItem>
                    <SelectItem value="4">仅本人</SelectItem>
                  </SelectGroup>
                </SelectContent>
              </Select>
            </Field>
            <Field>
              <FieldLabel htmlFor="role-remark">备注（可选）</FieldLabel>
              <Textarea
                id="role-remark"
                value={remark}
                onChange={(e) => setRemark(e.target.value)}
                rows={2}
              />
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

function EditRoleDialog({
  role,
  onClose,
  onSaved,
}: {
  role: RoleAdminResponse
  onClose: () => void
  onSaved: () => void
}) {
  const mutation = useUpdateRole()
  const [name, setName] = useState(role.name ?? '')
  const [dataScope, setDataScope] = useState(String(role.dataScope ?? 1))
  const [status, setStatus] = useState(role.enabled ? 'NORMAL' : 'DISABLED')
  const [remark, setRemark] = useState(role.remark ?? '')

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault()
    if (!role.id) return
    mutation.mutate(
      {
        id: role.id,
        body: { name: name.trim(), dataScope: Number(dataScope), status, remark: remark.trim() || undefined },
      },
      {
        onSuccess: () => {
          toast.success('角色已更新')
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
          <DialogTitle>编辑角色</DialogTitle>
          <DialogDescription className="font-mono">{role.code}</DialogDescription>
        </DialogHeader>
        <form onSubmit={handleSubmit} className="flex flex-col gap-4">
          <FieldGroup>
            <Field>
              <FieldLabel htmlFor="edit-role-name">角色名称</FieldLabel>
              <Input id="edit-role-name" value={name} onChange={(e) => setName(e.target.value)} required />
            </Field>
            <Field>
              <FieldLabel>数据范围</FieldLabel>
              <Select value={dataScope} onValueChange={setDataScope}>
                <SelectTrigger className="w-full">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectGroup>
                    <SelectItem value="1">全部数据</SelectItem>
                    <SelectItem value="2">本部门及以下</SelectItem>
                    <SelectItem value="3">本部门</SelectItem>
                    <SelectItem value="4">仅本人</SelectItem>
                  </SelectGroup>
                </SelectContent>
              </Select>
            </Field>
            <Field>
              <FieldLabel>状态</FieldLabel>
              <Select value={status} onValueChange={setStatus}>
                <SelectTrigger className="w-full">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectGroup>
                    <SelectItem value="NORMAL">启用</SelectItem>
                    <SelectItem value="DISABLED">停用</SelectItem>
                  </SelectGroup>
                </SelectContent>
              </Select>
            </Field>
            <Field>
              <FieldLabel htmlFor="edit-role-remark">备注（可选）</FieldLabel>
              <Textarea
                id="edit-role-remark"
                value={remark}
                onChange={(e) => setRemark(e.target.value)}
                rows={2}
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

function AssignPermissionsSheet({
  roleId,
  roleName,
  onClose,
}: {
  roleId: string
  roleName: string
  onClose: () => void
}) {
  const treeQuery = usePermissionTreeQuery()
  const detailQuery = useRoleDetailQuery(roleId)
  const loading = treeQuery.isPending || detailQuery.isPending

  return (
    <Sheet open onOpenChange={(open) => !open && onClose()}>
      <SheetContent className="flex w-full flex-col gap-0 sm:max-w-md">
        <SheetHeader>
          <SheetTitle>角色授权 · {roleName}</SheetTitle>
          <SheetDescription>勾选该角色可访问的菜单、按钮与接口权限，保存后即时生效</SheetDescription>
        </SheetHeader>
        {treeQuery.isError || detailQuery.isError ? (
          <div className="px-4 py-3">
            <Alert variant="destructive">
              <AlertTitle>加载失败</AlertTitle>
              <AlertDescription>
                {describeAuthError(treeQuery.error ?? detailQuery.error)}
              </AlertDescription>
            </Alert>
          </div>
        ) : loading ? (
          <div className="flex flex-1 flex-col gap-2 px-4 py-3">
            {Array.from({ length: 6 }).map((_, i) => (
              <Skeleton key={i} className="h-7 w-full" />
            ))}
          </div>
        ) : (
          <AssignPermissionsEditor
            roleId={roleId}
            tree={treeQuery.data ?? []}
            initialIds={detailQuery.data?.permissionIds ?? []}
            onClose={onClose}
          />
        )}
        {!loading && (treeQuery.isError || detailQuery.isError) && (
          <SheetFooter className="border-t px-4 py-3">
            <Button type="button" variant="outline" onClick={onClose}>
              关闭
            </Button>
          </SheetFooter>
        )}
      </SheetContent>
    </Sheet>
  )
}

function AssignPermissionsEditor({
  roleId,
  tree,
  initialIds,
  onClose,
}: {
  roleId: string
  tree: PermissionNodeResponse[]
  initialIds: string[]
  onClose: () => void
}) {
  const mutation = useAssignPermissions()
  const [selected, setSelected] = useState<Set<string>>(() => new Set(initialIds))

  const toggleNode = (node: PermissionNodeResponse, checked: boolean) => {
    const ids = collectSubtreeIds(node)
    setSelected((prev) => {
      const next = new Set(prev)
      if (checked) {
        ids.forEach((id) => next.add(id))
      } else {
        ids.forEach((id) => next.delete(id))
      }
      return next
    })
  }

  const handleSave = () => {
    mutation.mutate(
      { id: roleId, permissionIds: Array.from(selected) },
      {
        onSuccess: () => {
          toast.success('授权已更新，该角色下用户权限即时生效')
          onClose()
        },
        onError: (error) => toast.error(describeAuthError(error)),
      },
    )
  }

  return (
    <>
      <div className="flex-1 overflow-y-auto px-4 py-3">
        <PermissionTreeChecklist nodes={tree} selected={selected} onToggle={toggleNode} depth={0} />
      </div>
      <SheetFooter className="border-t px-4 py-3">
        <Button type="button" variant="outline" onClick={onClose}>
          取消
        </Button>
        <Button type="button" onClick={handleSave} disabled={mutation.isPending}>
          {mutation.isPending && <Spinner data-icon="inline-start" />}
          保存授权
        </Button>
      </SheetFooter>
    </>
  )
}

function PermissionTreeChecklist({
  nodes,
  selected,
  onToggle,
  depth,
}: {
  nodes: PermissionNodeResponse[]
  selected: Set<string>
  onToggle: (node: PermissionNodeResponse, checked: boolean) => void
  depth: number
}) {
  return (
    <ul className="flex flex-col gap-1">
      {nodes.map((node) => {
        const permission = node.node
        if (!permission?.id) return null
        const id = permission.id
        const checked = selected.has(id)
        const descendantIds = (node.children ?? []).flatMap((child) => collectSubtreeIds(child))
        const hasCheckedDescendant = descendantIds.some((d) => selected.has(d))
        return (
          <li key={id}>
            <label
              className="flex items-center gap-2 rounded-md px-1.5 py-1 text-sm hover:bg-muted/60"
              style={{ paddingLeft: `${depth * 16 + 6}px` }}
            >
              <Checkbox checked={checked} onCheckedChange={(value) => onToggle(node, value === true)} />
              <span className="truncate">{permission.name}</span>
              <span className="truncate font-mono text-[11px] text-muted-foreground">{permission.code}</span>
              {!checked && hasCheckedDescendant && (
                <Badge variant="outline" className="ml-auto text-[10px] font-normal">
                  部分
                </Badge>
              )}
            </label>
            {node.children && node.children.length > 0 && (
              <PermissionTreeChecklist
                nodes={node.children}
                selected={selected}
                onToggle={onToggle}
                depth={depth + 1}
              />
            )}
          </li>
        )
      })}
    </ul>
  )
}

