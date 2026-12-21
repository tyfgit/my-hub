package com.myhub.api.system.auth.domain;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * 刷新令牌仓储（MySQL）。
 */
public interface RefreshTokenRepository {

	void insert(RefreshToken token);

	Optional<RefreshToken> findByTokenHash(String tokenHash);

	/** 标记旧令牌已轮换（revoked_at + replaced_by）；返回 false 表示已被并发轮换/吊销。 */
	boolean markRotated(Long id, Long replacedBy, LocalDateTime revokedAt);

	/** 重放检测：吊销整族。 */
	void revokeFamily(String familyId, LocalDateTime revokedAt);

	/** 吊销用户在指定端的全部刷新令牌。 */
	void revokeByUserAndClient(Long userId, String clientType, LocalDateTime revokedAt);

	/** 吊销用户全部刷新令牌。 */
	void revokeAllByUser(Long userId, LocalDateTime revokedAt);

	/** 吊销用户除指定端外的全部刷新令牌（改密时保留当前端）。 */
	void revokeAllExceptClient(Long userId, String clientType, LocalDateTime revokedAt);

}