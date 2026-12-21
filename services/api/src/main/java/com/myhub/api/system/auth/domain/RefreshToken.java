package com.myhub.api.system.auth.domain;

import java.time.LocalDateTime;

/**
 * 刷新令牌（MySQL 只存 SHA-256 摘要；一次性轮换，重放吊销整族）。
 */
public record RefreshToken(Long id, Long userId, String tokenHash, String familyId, String clientType, String ip,
		String ua, LocalDateTime expiresAt, LocalDateTime revokedAt, Long replacedBy, LocalDateTime createdAt) {

	public boolean isRevoked() {
		return revokedAt != null;
	}

	public boolean isExpired(LocalDateTime now) {
		return !expiresAt.isAfter(now);
	}

}