import { useMemo, useState, type FormEvent } from 'react'
import { Plus, RefreshCw } from 'lucide-react'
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
import { Skeleton } from '@/components/ui/skeleton'
import { Spinner } from '@/components/ui/spinner'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { useAuth } from '@/features/auth/hooks/useAuth'
import { describeAuthError } from '@/features/auth/error-messages'
import { PERMISSION_TYPE_LABEL, labelOf } from '@/features/system/constants'
import type { PermissionNodeResponse, PermissionResponse } from '@/lib/api'
import { flattenPermissionTree } from '../utils'
import { useCreatePermission, useDeletePermission, usePermissionTree, useUpdatePermission } from '../hooks/usePermissions'

interface FormState {
  open: boolean
  mode: 'create' | 'edit'
  parentId: string
  editing?: PermissionResponse
}

export function PermissionsPage() {
  const auth = useAuth()
  const can = (code: string) => auth.permissions.includes(code)
  const query = usePermissionTree()
  const tree = useMemo(() => query.data ?? [], [query.data])
  const flat = useMemo(() => flattenPermissionTree(tree), [tree])

  const [form, setForm] = useState<FormState | null>(null)
  const [deleting, setDeleting] = useState<PermissionResponse | null>(null)

  const invalidate = () => void query.refetch()

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div className="flex flex-col gap-1">
          <h2 className="text-lg font-semibold tracking-tight">权限管理</h2>
          <p className="text-sm text-muted-foreground">维护菜单、按钮与接口权限码树；变更后所有会话即时重新装载权限</p>
        </div>
        <div className="flex items-center gap-2">
          <Button variant="ghost" size="sm" onClick={invalidate} disabled={query.isFetching}>
            <RefreshCw data-icon="inline-start" />
            刷新
          </Button>
          {can('system:permission:create') && (
            <Button
              size="sm"
              onClick={() => setForm({ open: true, mode: 'create', parentId: '0' })}
            >
              <Plus data-icon="inline-start" />
              新增根权限
            </Button>
          )}
        </div>
      </div>

      <Card className="shadow-xs">
        <CardHeader>
          <p className="text-xs text-muted-foreground">
            共 {flat.length} 个权限节点；菜单含子菜单与按钮，接口权限用于后端鉴权
          </p>
        </CardHeader>
        <CardContent>
          {query.isError ? (
            <Alert variant="destructive">
              <AlertTitle>权限树加载失败</AlertTitle>
              <AlertDescription>{describeAuthError(query.error)}</AlertDescription>
            </Alert>
          ) : query.isPending ? (
            <div className="flex flex-col gap-2">
              {Array.from({ length: 6 }).map((_, i) => (
                <Skeleton key={i} className="h-8 w-full" />
              ))}
            </div>
          ) : flat.length === 0 ? (
            <p className="py-6 text-center text-sm text-muted-foreground">暂无权限节点</p>
          ) : (
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>权限名称 / 编码</TableHead>
                  <TableHead>类型</TableHead>
                  <TableHead>路由路径</TableHead>
                  <TableHead>排序</TableHead>
                  <TableHead>状态</TableHead>
                  <TableHead className="text-right">操作</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                <PermissionRows
                  nodes={tree}
                  depth={0}
                  canCreate={can('system:permission:create')}
                  canUpdate={can('system:permission:update')}
                  canDelete={can('system:permission:delete')}
                  onCreateChild={(parentId) => setForm({ open: true, mode: 'create', parentId })}
                  onEdit={(permission) =>
                    setForm({
                      open: true,
                      mode: 'edit',
                      parentId: permission.parentId || '0',
                      editing: permission,
                    })
                  }
                  onDelete={setDeleting}
                />
              </TableBody>
            </Table>
          )}
        </CardContent>
      </Card>

      {form?.open && (
        <PermissionFormDialog
          form={form}
          flat={flat}
          onClose={() => setForm(null)}
          onSaved={invalidate}
        />
      )}

      <AlertDialog open={deleting !== null} onOpenChange={(open) => !open && setDeleting(null)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>删除权限节点</AlertDialogTitle>
            <AlertDialogDescription>
              将删除权限「{deleting?.name}」（{deleting?.code}）。存在子节点或被角色引用时无法删除。
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>取消</AlertDialogCancel>
            <DeletePermissionConfirm
              permission={deleting}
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

function PermissionRows({
  nodes,
  depth,
  canCreate,
  canUpdate,
  canDelete,
  onCreateChild,
  onEdit,
  onDelete,
}: {
  nodes: PermissionNodeResponse[]
  depth: number
  canCreate: boolean
  canUpdate: boolean
  canDelete: boolean
  onCreateChild: (parentId: string) => void
  onEdit: (permission: PermissionResponse) => void
  onDelete: (permission: PermissionResponse) => void
}) {
  return (
    <>
      {nodes.map((node) => {
        const permission = node.node
        if (!permission?.id) return null
        return (
          <>
            <TableRow key={permission.id}>
              <TableCell style={{ paddingLeft: `${depth * 20 + 8}px` }}>
                <div className="flex flex-col leading-tight">
                  <span className="font-medium">{permission.name}</span>
                  <span className="font-mono text-[11px] text-muted-foreground">{permission.code}</span>
                </div>
              </TableCell>
              <TableCell>
                <Badge variant="outline" className="text-xs font-normal">
                  {labelOf(PERMISSION_TYPE_LABEL, permission.type)}
                </Badge>
              </TableCell>
              <TableCell className="font-mono text-xs text-muted-foreground">
                {permission.path || '—'}
              </TableCell>
              <TableCell className="text-xs tabular-nums text-muted-foreground">
                {permission.sort ?? '—'}
              </TableCell>
              <TableCell>
                <Badge variant={permission.enabled === false ? 'destructive' : 'secondary'}>
                  {permission.enabled === false ? '停用' : '启用'}
                </Badge>
              </TableCell>
              <TableCell className="text-right">
                <div className="flex justify-end gap-1">
                  {canCreate && (
                    <Button variant="ghost" size="xs" onClick={() => onCreateChild(permission.id ?? '0')}>
                      新增子节点
                    </Button>
                  )}
                  {canUpdate && (
                    <Button variant="ghost" size="xs" onClick={() => onEdit(permission)}>
                      编辑
                    </Button>
                  )}
                  {canDelete && (
                    <Button
                      variant="ghost"
                      size="xs"
                      className="text-destructive hover:text-destructive"
                      onClick={() => onDelete(permission)}
                    >
                      删除
                    </Button>
                  )}
                </div>
              </TableCell>
            </TableRow>
            {node.children && node.children.length > 0 && (
              <PermissionRows
                nodes={node.children}
                depth={depth + 1}
                canCreate={canCreate}
                canUpdate={canUpdate}
                canDelete={canDelete}
                onCreateChild={onCreateChild}
                onEdit={onEdit}
                onDelete={onDelete}
              />
            )}
          </>
        )
      })}
    </>
  )
}

function DeletePermissionConfirm({
  permission,
  onDone,
}: {
  permission: PermissionResponse | null
  onDone: () => void
}) {
  const mutation = useDeletePermission()
  return (
    <AlertDialogAction
      variant="destructive"
      disabled={mutation.isPending || !permission?.id}
      onClick={(e) => {
        e.preventDefault()
        if (!permission?.id) return
        mutation.mutate(permission.id, {
          onSuccess: () => {
            toast.success('权限节点已删除')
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

function PermissionFormDialog({
  form,
  flat,
  onClose,
  onSaved,
}: {
  form: FormState
  flat: ReturnType<typeof flattenPermissionTree>
  onClose: () => void
  onSaved: () => void
}) {
  const createMutation = useCreatePermission()
  const updateMutation = useUpdatePermission()
  const editing = form.editing
  const [parentId, setParentId] = useState(form.parentId)
  const [type, setType] = useState(editing?.type ?? 'MENU')
  const [code, setCode] = useState(editing?.code ?? '')
  const [name, setName] = useState(editing?.name ?? '')
  const [path, setPath] = useState(editing?.path ?? '')
  const [component, setComponent] = useState(editing?.component ?? '')
  const [icon, setIcon] = useState(editing?.icon ?? '')
  const [sort, setSort] = useState(String(editing?.sort ?? 0))
  const [enabled, setEnabled] = useState(editing?.enabled !== false)

  const pending = createMutation.isPending || updateMutation.isPending

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault()
    const body = {
      parentId: parentId === '0' ? '0' : parentId,
      type,
      code: code.trim(),
      name: name.trim(),
      path: path.trim() || undefined,
      component: component.trim() || undefined,
      icon: icon.trim() || undefined,
      sort: Number(sort) || 0,
      enabled,
    }
    const onSuccess = () => {
      toast.success(form.mode === 'create' ? '权限节点已创建' : '权限节点已更新')
      onSaved()
      onClose()
    }
    const onError = (error: unknown) => toast.error(describeAuthError(error))
    if (form.mode === 'create') {
      createMutation.mutate(body, { onSuccess, onError })
    } else if (editing?.id) {
      updateMutation.mutate({ id: editing.id, body }, { onSuccess, onError })
    }
  }

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-h-[90vh] overflow-y-auto sm:max-w-lg">
        <DialogHeader>
          <DialogTitle>{form.mode === 'create' ? '新增权限节点' : '编辑权限节点'}</DialogTitle>
          <DialogDescription>
            {form.mode === 'create' ? '选择父级节点；根节点父级保持“无（根节点）”' : editing?.code}
          </DialogDescription>
        </DialogHeader>
        <form onSubmit={handleSubmit} className="flex flex-col gap-4">
          <FieldGroup>
            <Field>
              <FieldLabel>父级节点</FieldLabel>
              <Select value={parentId} onValueChange={setParentId}>
                <SelectTrigger className="w-full">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectGroup>
                    <SelectItem value="0">无（根节点）</SelectItem>
                    {flat
                      .filter((item) => item.id !== editing?.id)
                      .map((item) => (
                        <SelectItem key={item.id} value={item.id}>
                          {'　'.repeat(item.depth)}
                          {item.name}（{item.code}）
                        </SelectItem>
                      ))}
                  </SelectGroup>
                </SelectContent>
              </Select>
            </Field>
            <div className="grid grid-cols-2 gap-3">
              <Field>
                <FieldLabel>类型</FieldLabel>
                <Select value={type} onValueChange={setType}>
                  <SelectTrigger className="w-full">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectGroup>
                      <SelectItem value="MENU">菜单</SelectItem>
                      <SelectItem value="BUTTON">按钮</SelectItem>
                      <SelectItem value="API">接口</SelectItem>
                    </SelectGroup>
                  </SelectContent>
                </Select>
              </Field>
              <Field>
                <FieldLabel htmlFor="perm-sort">排序</FieldLabel>
                <Input
                  id="perm-sort"
                  type="number"
                  value={sort}
                  onChange={(e) => setSort(e.target.value)}
                />
              </Field>
            </div>
            <Field>
              <FieldLabel htmlFor="perm-code">权限码</FieldLabel>
              <Input
                id="perm-code"
                value={code}
                onChange={(e) => setCode(e.target.value)}
                placeholder="如 system:user:list"
                className="font-mono"
                required
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="perm-name">名称</FieldLabel>
              <Input id="perm-name" value={name} onChange={(e) => setName(e.target.value)} required />
            </Field>
            <Field>
              <FieldLabel htmlFor="perm-path">路由路径（可选）</FieldLabel>
              <Input id="perm-path" value={path} onChange={(e) => setPath(e.target.value)} />
            </Field>
            <div className="grid grid-cols-2 gap-3">
              <Field>
                <FieldLabel htmlFor="perm-component">组件标识（可选）</FieldLabel>
                <Input
                  id="perm-component"
                  value={component}
                  onChange={(e) => setComponent(e.target.value)}
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="perm-icon">图标名（可选）</FieldLabel>
                <Input id="perm-icon" value={icon} onChange={(e) => setIcon(e.target.value)} />
              </Field>
            </div>
            <label className="flex items-center gap-2 text-sm">
              <Checkbox checked={enabled} onCheckedChange={(value) => setEnabled(value === true)} />
              启用该权限
            </label>
          </FieldGroup>
          <DialogFooter>
            <Button type="button" variant="outline" onClick={onClose}>
              取消
            </Button>
            <Button type="submit" disabled={pending}>
              {pending && <Spinner data-icon="inline-start" />}
              保存
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}