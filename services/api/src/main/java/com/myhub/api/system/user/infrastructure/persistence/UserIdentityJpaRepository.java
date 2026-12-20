package com.myhub.api.system.user.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * sys_user_identity 数据访问。
 */
public interface UserIdentityJpaRepository extends JpaRepository<UserIdentityJpaEntity, Long> {

	Optional<UserIdentityJpaEntity> findByIdAndDeleted(Long id, Long deleted);

	Optional<UserIdentityJpaEntity> findByProviderAndProviderUidAndDeleted(String provider, String providerUid,
			Long deleted);

	Optional<UserIdentityJpaEntity> findByUserIdAndProviderAndDeleted(Long userId, String provider, Long deleted);

	List<UserIdentityJpaEntity> findByUserIdAndDeletedOrderByCreatedAtAsc(Long userId, Long deleted);

	long countByUserIdAndDeleted(Long userId, Long deleted);

	@Modifying
	@Query("update UserIdentityJpaEntity i set i.deleted = i.id, i.updatedAt = :now where i.id = :id and i.deleted = 0")
	int softDeleteById(@Param("id") Long id, @Param("now") LocalDateTime now);

	@Modifying
	@Query("update UserIdentityJpaEntity i set i.deleted = i.id, i.updatedAt = :now where i.userId = :userId and i.deleted = 0")
	int softDeleteByUserId(@Param("userId") Long userId, @Param("now") LocalDateTime now);

}