package com.myhub.api.system.permission.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * sys_permission 数据访问。
 */
public interface PermissionJpaRepository extends JpaRepository<PermissionJpaEntity, Long> {

	Optional<PermissionJpaEntity> findByIdAndDeleted(Long id, Long deleted);

	Optional<PermissionJpaEntity> findByCodeAndDeleted(String code, Long deleted);

	List<PermissionJpaEntity> findByIdInAndDeleted(Collection<Long> ids, Long deleted);

	List<PermissionJpaEntity> findByDeletedOrderByParentIdAscSortAscIdAsc(Long deleted);

	boolean existsByParentIdAndDeleted(Long parentId, Long deleted);

	@Modifying
	@Query("update PermissionJpaEntity p set p.deleted = p.id, p.updatedAt = :now where p.id = :id and p.deleted = 0")
	int softDeleteById(@Param("id") Long id, @Param("now") LocalDateTime now);

}