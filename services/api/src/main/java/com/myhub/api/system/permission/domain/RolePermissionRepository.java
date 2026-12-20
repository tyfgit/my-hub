package com.myhub.api.system.permission.domain;

import java.util.Collection;
import java.util.List;

/**
 * 角色-权限关联仓储端口（sys_role_permission，由权限模块持有：角色只是被授权对象）。
 */
public interface RolePermissionRepository {

	List<Long> findPermissionIdsByRoleId(Long roleId);

	List<Long> findPermissionIdsByRoleIds(Collection<Long> roleIds);

	boolean replaceRolePermissions(Long roleId, Collection<Long> permissionIds);

	void removeAllByRoleId(Long roleId);

	long countByPermissionId(Long permissionId);

}