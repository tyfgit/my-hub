package com.myhub.api.system.permission.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

/**
 * sys_role_permission 数据访问。
 */
public interface RolePermissionJpaRepository extends JpaRepository<RolePermissionJpaEntity, Long> {

	List<RolePermissionJpaEntity> findByRoleIdAndDeleted(Long roleId, Long deleted);

	List<RolePermissionJpaEntity> findByRoleIdInAndDeleted(Collection<Long> roleIds, Long deleted);

	long countByPermissionIdAndDeleted(Long permissionId, Long deleted);

	@Modifying
	@Query("update RolePermissionJpaEntity rp set rp.deleted = rp.id where rp.id in :ids and rp.deleted = 0")
	int softDeleteByIds(@Param("ids") Collection<Long> ids);

	@Modifying
	@Query("update RolePermissionJpaEntity rp set rp.deleted = rp.id where rp.roleId = :roleId and rp.deleted = 0")
	int softDeleteByRoleId(@Param("roleId") Long roleId);

}