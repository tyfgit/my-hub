export const CLIENT_TYPE_LABEL: Record<string, string> = {
  ADMIN: '管理后台',
  WEB: 'Web 站点',
  MOBILE: '移动端',
}

export const LOGIN_TYPE_LABEL: Record<string, string> = {
  PASSWORD: '账号密码',
  REFRESH: '令牌续期',
  EMAIL_CODE: '邮箱验证码',
  SMS_CODE: '手机验证码',
  WECHAT: '微信',
  QQ: 'QQ',
}

export const LOGIN_ACTION_LABEL: Record<string, string> = {
  LOGIN: '登录',
  LOGOUT: '登出',
  REGISTER: '注册',
  REFRESH: '令牌续期',
  CHANGE_PASSWORD: '修改密码',
  KICK: '强制下线',
  BIND: '绑定',
  UNBIND: '解绑',
  ADMIN_CHANGE: '后台变更',
}

export function labelOf(map: Record<string, string>, code: string | undefined): string {
  if (!code) return '—'
  return map[code.toUpperCase()] ?? code
}

export function formatDateTime(value: string | undefined): string {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return date.toLocaleString('zh-CN', { hour12: false })
}

export const PERMISSION_TYPE_LABEL: Record<string, string> = {
  MENU: '菜单',
  BUTTON: '按钮',
  API: '接口',
}

export const DATA_SCOPE_LABEL: Record<number, string> = {
  1: '全部数据',
  2: '本部门及以下',
  3: '本部门',
  4: '仅本人',
}

export function dataScopeLabel(scope: number | undefined): string {
  if (scope === undefined) return '—'
  return DATA_SCOPE_LABEL[scope] ?? `范围 ${scope}`
}