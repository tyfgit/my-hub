import { ChangePasswordCard } from './ChangePasswordCard'
import { IdentitiesCard } from './IdentitiesCard'

/** 账号设置：登录方式绑定 + 修改密码 */
export function AccountPage() {
  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-col gap-1">
        <h2 className="text-base font-medium">账号设置</h2>
        <p className="text-sm text-muted-foreground">管理登录方式与账号密码，当前仅展示已脱敏的绑定信息。</p>
      </div>
      <div className="grid gap-4 lg:grid-cols-2">
        <IdentitiesCard />
        <ChangePasswordCard />
      </div>
    </div>
  )
}