package com.myhub.api.system.role.domain;

import com.myhub.api.common.PageResult;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 角色仓储端口。
 */
public interface RoleRepository {

	Optional<Role> findById(Long id);

	List<Role> findByIds(Collection<Long> ids);

	Optional<Role> findByCode(String code);

	Role insert(Role role);

	void update(Long id, String name, int dataScope, RoleStatus status, String remark);

	void softDelete(Long id);

	/**
	 * 全部未删除角色，按创建时间升序（角色选项/下拉用）。
	 */
	List<Role> findAllOrdered();

	PageResult<Role> search(String keyword, RoleStatus status, int page, int size);

}