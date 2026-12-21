package com.myhub.api.system.auth.domain;

import java.util.Set;

/**
 * 用户权限缓存条目：带权限版本号，版本落后即失效（权限变更后递增 sys_user.perm_version）。
 */
public record PermissionCacheEntry(long version, Set<String> permissions) {
}