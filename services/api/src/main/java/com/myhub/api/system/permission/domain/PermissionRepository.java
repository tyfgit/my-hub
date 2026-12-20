package com.myhub.api.system.permission.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 权限仓储端口（sys_permission）。
 */
public interface PermissionRepository {

	Optional<Permission> findById(Long id);

	Optional<Permission> findByCode(String code);

	List<Permission> findByIds(Collection<Long> ids);

	/**
	 * 全部未删除权限，按 parent_id、sort、id 排序（用于构建权限树）。
	 */
	List<Permission> findAllOrdered();

	Permission insert(Permission permission);

	void update(Long id, Long parentId, PermissionType type, String code, String name, String path, String component,
			String icon, int sort, boolean enabled);

	void softDelete(Long id);

	boolean existsChild(Long parentId);

}