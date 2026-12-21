package com.myhub.api.system.auth.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * sys_refresh_token 数据访问。
 */
public interface RefreshTokenJpaRepository extends JpaRepository<RefreshTokenJpaEntity, Long> {

	Optional<RefreshTokenJpaEntity> findByTokenHashAndDeleted(String tokenHash, Long deleted);

	Optional<RefreshTokenJpaEntity> findByIdAndDeleted(Long id, Long deleted);

	/** 一次性轮换：只有 revoked_at 仍为空时才生效（返回受影响行数，0 表示已被并发轮换）。 */
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("update RefreshTokenJpaEntity t set t.revokedAt = :now, t.replacedBy = :replacedBy, t.updatedAt = :now "
			+ "where t.id = :id and t.revokedAt is null")
	int markRotated(@Param("id") Long id, @Param("replacedBy") Long replacedBy, @Param("now") LocalDateTime now);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("update RefreshTokenJpaEntity t set t.revokedAt = :now, t.updatedAt = :now "
			+ "where t.familyId = :familyId and t.revokedAt is null")
	int revokeFamily(@Param("familyId") String familyId, @Param("now") LocalDateTime now);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("update RefreshTokenJpaEntity t set t.revokedAt = :now, t.updatedAt = :now "
			+ "where t.userId = :userId and t.clientType = :clientType and t.revokedAt is null")
	int revokeByUserAndClient(@Param("userId") Long userId, @Param("clientType") String clientType,
			@Param("now") LocalDateTime now);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("update RefreshTokenJpaEntity t set t.revokedAt = :now, t.updatedAt = :now "
			+ "where t.userId = :userId and t.revokedAt is null")
	int revokeAllByUser(@Param("userId") Long userId, @Param("now") LocalDateTime now);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("update RefreshTokenJpaEntity t set t.revokedAt = :now, t.updatedAt = :now "
			+ "where t.userId = :userId and t.clientType <> :clientType and t.revokedAt is null")
	int revokeAllExceptClient(@Param("userId") Long userId, @Param("clientType") String clientType,
			@Param("now") LocalDateTime now);

}