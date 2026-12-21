package com.myhub.api.system.user.infrastructure.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/**
 * sys_user 数据访问。所有查询显式过滤 deleted = 0。
 */
public interface UserJpaRepository extends JpaRepository<UserJpaEntity, Long> {

	Optional<UserJpaEntity> findByIdAndDeleted(Long id, Byte deleted);

	long countByDeleted(Byte deleted);

	/**
	 * 管理端分页检索：status 可空；keyword 匹配昵称前缀或登录标识精确值（避免前置通配 LIKE）。
	 */
	@Query("""
			select u from UserJpaEntity u
			where u.deleted = 0
			  and (:status is null or u.status = :status)
			  and (:kwPrefix is null or u.nickname like :kwPrefix escape '\\'
			       or exists (select 1 from UserIdentityJpaEntity i
			                  where i.userId = u.id and i.deleted = 0 and i.providerUid = :kwExact))
			order by u.createdAt desc, u.id desc
			""")
	Page<UserJpaEntity> search(@Param("status") Byte status, @Param("kwPrefix") String kwPrefix,
			@Param("kwExact") String kwExact, Pageable pageable);

	/**
	 * 权限树变更后全量递增权限版本，使所有会话的权限缓存失效。
	 */
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("update UserJpaEntity u set u.permVersion = u.permVersion + 1 where u.deleted = 0")
	int incrementAllPermissionVersions();

}