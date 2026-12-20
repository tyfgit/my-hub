package com.myhub.api.system.role.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

/**
 * sys_user_role 数据访问。
 */
public interface UserRoleJpaRepository extends JpaRepository<UserRoleJpaEntity, Long> {

	List<UserRoleJpaEntity> findByUserIdAndDeleted(Long userId, Long deleted);

	List<UserRoleJpaEntity> findByRoleIdAndDeleted(Long roleId, Long deleted);

	long countByRoleIdAndDeleted(Long roleId, Long deleted);

	@Modifying
	@Query("update UserRoleJpaEntity ur set ur.deleted = ur.id where ur.id in :ids and ur.deleted = 0")
	int softDeleteByIds(@Param("ids") Collection<Long> ids);

	@Modifying
	@Query("update UserRoleJpaEntity ur set ur.deleted = ur.id where ur.userId = :userId and ur.deleted = 0")
	int softDeleteByUserId(@Param("userId") Long userId);

	@Modifying
	@Query("update UserRoleJpaEntity ur set ur.deleted = ur.id where ur.roleId = :roleId and ur.deleted = 0")
	int softDeleteByRoleId(@Param("roleId") Long roleId);

}