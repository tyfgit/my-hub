package com.myhub.api.system.role.infrastructure.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * sys_role 数据访问。
 */
public interface RoleJpaRepository extends JpaRepository<RoleJpaEntity, Long> {

	Optional<RoleJpaEntity> findByIdAndDeleted(Long id, Long deleted);

	Optional<RoleJpaEntity> findByCodeAndDeleted(String code, Long deleted);

	List<RoleJpaEntity> findByIdInAndDeleted(Collection<Long> ids, Long deleted);

	@Query("""
			select r from RoleJpaEntity r
			where r.deleted = 0
			  and (:status is null or r.status = :status)
			  and (:kwPrefix is null or r.code like :kwPrefix escape '\\' or r.name like :kwPrefix escape '\\')
			order by r.createdAt asc, r.id asc
			""")
	Page<RoleJpaEntity> search(@Param("status") Byte status, @Param("kwPrefix") String kwPrefix, Pageable pageable);

	List<RoleJpaEntity> findByDeletedOrderByCreatedAtAscIdAsc(Long deleted);

	@Modifying
	@Query("update RoleJpaEntity r set r.deleted = r.id, r.updatedAt = :now where r.id = :id and r.deleted = 0")
	int softDeleteById(@Param("id") Long id, @Param("now") LocalDateTime now);

}