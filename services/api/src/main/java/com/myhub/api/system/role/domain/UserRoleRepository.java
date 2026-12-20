package com.myhub.api.system.role.domain;

import java.util.Collection;
import java.util.List;

/**
 * 用户-角色关联仓储端口（sys_user_role）。
 */
public interface UserRoleRepository {

	List<Long> findRoleIdsByUserId(Long userId);

	List<Long> findUserIdsByRoleId(Long roleId);

	long countByRoleId(Long roleId);

	/**
	 * 全量替换某用户的角色集合：删除不在 roleIds 内的关联，新增缺失的关联；返回是否有变更。
	 */
	boolean replaceUserRoles(Long userId, Collection<Long> roleIds);

	void removeAllByUserId(Long userId);

	void removeAllByRoleId(Long roleId);

}