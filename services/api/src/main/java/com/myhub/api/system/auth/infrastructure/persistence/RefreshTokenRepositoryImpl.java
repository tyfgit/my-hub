package com.myhub.api.system.auth.infrastructure.persistence;

import com.myhub.api.system.auth.domain.RefreshToken;
import com.myhub.api.system.auth.domain.RefreshTokenRepository;

import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * RefreshTokenRepository 的 JPA 实现。
 */
@Repository
public class RefreshTokenRepositoryImpl implements RefreshTokenRepository {

	private final RefreshTokenJpaRepository jpa;

	public RefreshTokenRepositoryImpl(RefreshTokenJpaRepository jpa) {
		this.jpa = jpa;
	}

	@Override
	public void insert(RefreshToken token) {
		RefreshTokenJpaEntity entity = new RefreshTokenJpaEntity();
		entity.setId(token.id());
		entity.setUserId(token.userId());
		entity.setTokenHash(token.tokenHash());
		entity.setFamilyId(token.familyId());
		entity.setClientType(token.clientType());
		entity.setIp(token.ip());
		entity.setUa(token.ua());
		entity.setExpiresAt(token.expiresAt());
		entity.setRevokedAt(token.revokedAt());
		entity.setReplacedBy(token.replacedBy());
		entity.setDeleted(0L);
		jpa.saveAndFlush(entity);
	}

	@Override
	public Optional<RefreshToken> findByTokenHash(String tokenHash) {
		return jpa.findByTokenHashAndDeleted(tokenHash, 0L).map(this::toDomain);
	}

	@Override
	public boolean markRotated(Long id, Long replacedBy, LocalDateTime revokedAt) {
		return jpa.markRotated(id, replacedBy, revokedAt) > 0;
	}

	@Override
	public void revokeFamily(String familyId, LocalDateTime revokedAt) {
		jpa.revokeFamily(familyId, revokedAt);
	}

	@Override
	public void revokeByUserAndClient(Long userId, String clientType, LocalDateTime revokedAt) {
		jpa.revokeByUserAndClient(userId, clientType, revokedAt);
	}

	@Override
	public void revokeAllByUser(Long userId, LocalDateTime revokedAt) {
		jpa.revokeAllByUser(userId, revokedAt);
	}

	@Override
	public void revokeAllExceptClient(Long userId, String clientType, LocalDateTime revokedAt) {
		jpa.revokeAllExceptClient(userId, clientType, revokedAt);
	}

	private RefreshToken toDomain(RefreshTokenJpaEntity e) {
		return new RefreshToken(e.getId(), e.getUserId(), e.getTokenHash(), e.getFamilyId(), e.getClientType(),
				e.getIp(), e.getUa(), e.getExpiresAt(), e.getRevokedAt(), e.getReplacedBy(), e.getCreatedAt());
	}

}