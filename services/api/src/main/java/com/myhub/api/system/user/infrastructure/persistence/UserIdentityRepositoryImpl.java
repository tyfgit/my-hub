package com.myhub.api.system.user.infrastructure.persistence;

import com.myhub.api.system.user.domain.IdentityProvider;
import com.myhub.api.system.user.domain.UserIdentity;
import com.myhub.api.system.user.domain.UserIdentityRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * UserIdentityRepository 的 JPA 实现。
 */
@Repository
public class UserIdentityRepositoryImpl implements UserIdentityRepository {

	private final UserIdentityJpaRepository jpa;

	private final Clock clock;

	public UserIdentityRepositoryImpl(UserIdentityJpaRepository jpa, Clock clock) {
		this.jpa = jpa;
		this.clock = clock;
	}

	@Override
	public Optional<UserIdentity> findByProviderAndUid(IdentityProvider provider, String providerUid) {
		return jpa.findByProviderAndProviderUidAndDeleted(provider.code(), providerUid, 0L).map(this::toDomain);
	}

	@Override
	public Optional<UserIdentity> findById(Long id) {
		return jpa.findByIdAndDeleted(id, 0L).map(this::toDomain);
	}

	@Override
	public Optional<UserIdentity> findByUserIdAndProvider(Long userId, IdentityProvider provider) {
		return jpa.findByUserIdAndProviderAndDeleted(userId, provider.code(), 0L).map(this::toDomain);
	}

	@Override
	public List<UserIdentity> findByUserId(Long userId) {
		return jpa.findByUserIdAndDeletedOrderByCreatedAtAsc(userId, 0L).stream().map(this::toDomain).toList();
	}

	@PersistenceContext
	private EntityManager entityManager;

	@Override
	public UserIdentity insert(UserIdentity identity) {
		UserIdentityJpaEntity entity = new UserIdentityJpaEntity();
		entity.setId(identity.id());
		entity.setUserId(identity.userId());
		entity.setProvider(identity.provider().code());
		entity.setProviderUid(identity.providerUid());
		entity.setCredential(identity.credential());
		entity.setVerifiedAt(identity.verifiedAt());
		entity.setDeleted(0L);
		entityManager.persist(entity);
		entityManager.flush();
		return toDomain(entity);
	}

	@Override
	public void updateCredential(Long identityId, String credential) {
		UserIdentityJpaEntity entity = jpa.findByIdAndDeleted(identityId, 0L).orElseThrow();
		entity.setCredential(credential);
	}

	@Override
	public void updateVerifiedAt(Long identityId, LocalDateTime verifiedAt) {
		UserIdentityJpaEntity entity = jpa.findByIdAndDeleted(identityId, 0L).orElseThrow();
		entity.setVerifiedAt(verifiedAt);
	}

	@Override
	public void softDelete(Long identityId) {
		jpa.softDeleteById(identityId, LocalDateTime.now(clock));
	}

	@Override
	public void softDeleteByUserId(Long userId) {
		jpa.softDeleteByUserId(userId, LocalDateTime.now(clock));
	}

	@Override
	public long countByUserId(Long userId) {
		return jpa.countByUserIdAndDeleted(userId, 0L);
	}

	private UserIdentity toDomain(UserIdentityJpaEntity e) {
		return new UserIdentity(e.getId(), e.getUserId(), IdentityProvider.fromCode(e.getProvider()), e.getProviderUid(),
				e.getCredential(), e.getVerifiedAt(), e.getCreatedAt());
	}

}