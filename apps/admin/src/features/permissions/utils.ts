import type { PermissionNodeResponse } from '@/lib/api'

/** 权限树扁平化节点（带层级），用于表格展示与下拉选择 */
export interface FlatPermission {
  id: string
  parentId: string
  code: string
  name: string
  type: string
  depth: number
}

export function flattenPermissionTree(nodes: PermissionNodeResponse[], depth = 0): FlatPermission[] {
  const out: FlatPermission[] = []
  for (const node of nodes) {
    const permission = node.node
    if (permission?.id) {
      out.push({
        id: permission.id,
        parentId: permission.parentId || '0',
        code: permission.code ?? '',
        name: permission.name ?? '',
        type: permission.type ?? '',
        depth,
      })
      if (node.children?.length) {
        out.push(...flattenPermissionTree(node.children, depth + 1))
      }
    }
  }
  return out
}

/** 收集节点及其全部后代 ID */
export function collectSubtreeIds(node: PermissionNodeResponse): string[] {
  const ids: string[] = []
  if (node.node?.id) ids.push(node.node.id)
  for (const child of node.children ?? []) {
    ids.push(...collectSubtreeIds(child))
  }
  return ids
}

/** 按 ID 查找节点 */
export function findNode(nodes: PermissionNodeResponse[], id: string): PermissionNodeResponse | undefined {
  for (const node of nodes) {
    if (node.node?.id === id) return node
    const found = findNode(node.children ?? [], id)
    if (found) return found
  }
  return undefined
}