package com.myhub.api.system.user.infrastructure.persistence;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.common.PageResult;
import com.myhub.api.system.user.domain.User;
import com.myhub.api.system.user.domain.UserRepository;
import com.myhub.api.system.user.domain.UserStatus;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * UserRepository 的 JPA 实现（infra 层，事务由应用层 @Transactional 控制）。
 */
@Repository
public class UserRepositoryImpl implements UserRepository {

	private final UserJpaRepository jpa;

	private final Clock clock;

	public UserRepositoryImpl(UserJpaRepository jpa, Clock clock) {
		this.jpa = jpa;
		this.clock = clock;
	}

	@Override
	public Optional<User> findById(Long id) {
		return jpa.findByIdAndDeleted(id, (byte) 0).map(this::toDomain);
	}

	@PersistenceContext
	private EntityManager entityManager;

	@Override
	public User insert(User user) {
		UserJpaEntity entity = new UserJpaEntity();
		entity.setId(user.id());
		entity.setNickname(user.nickname());
		entity.setAvatarUrl(user.avatarUrl());
		entity.setStatus((byte) user.status().code());
		entity.setPermVersion(user.permVersion());
		entity.setDeleted((byte) 0);
		// 应用侧雪花 ID 非空，save() 会走 merge 并把 version=0 视作已存在行导致乐观锁失败，故用 persist
		entityManager.persist(entity);
		entityManager.flush();
		return toDomain(entity);
	}

	@Override
	public void updateProfile(Long userId, String nickname, String avatarUrl) {
		UserJpaEntity entity = load(userId);
		entity.setNickname(nickname);
		entity.setAvatarUrl(avatarUrl);
	}

	@Override
	public void updateStatus(Long userId, UserStatus status) {
		load(userId).setStatus((byte) status.code());
	}

	@Override
	public void updateLastLoginAt(Long userId, LocalDateTime time) {
		load(userId).setLastLoginAt(time);
	}

	@Override
	public long incrementPermissionVersion(Long userId) {
		UserJpaEntity entity = load(userId);
		long next = entity.getPermVersion() + 1;
		entity.setPermVersion(next);
		return next;
	}

	@Override
	public long incrementAllPermissionVersions() {
		return jpa.incrementAllPermissionVersions();
	}

	@Override
	public void softDelete(Long userId) {
		load(userId).setDeleted((byte) 1);
	}

	@Override
	public long countAll() {
		return jpa.countByDeleted((byte) 0);
	}

	@Override
	public PageResult<User> search(String keyword, UserStatus status, int page, int size) {
		int p = PageResult.normalizePage(page);
		int s = PageResult.normalizeSize(size);
		String kw = keyword == null ? "" : keyword.trim();
		String kwPrefix = kw.isEmpty() ? null : escapeLike(kw) + "%";
		String kwExact = kw.isEmpty() ? null : kw.toLowerCase();
		Byte statusCode = status == null ? null : (byte) status.code();
		Page<UserJpaEntity> result = jpa.search(statusCode, kwPrefix, kwExact, PageRequest.of(p - 1, s));
		return PageResult.of(result.getContent().stream().map(this::toDomain).toList(), result.getTotalElements(), p, s);
	}

	private UserJpaEntity load(Long userId) {
		return jpa.findByIdAndDeleted(userId, (byte) 0)
			.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "用户不存在"));
	}

	private User toDomain(UserJpaEntity e) {
		return new User(e.getId(), e.getNickname(), e.getAvatarUrl(), UserStatus.fromCode(e.getStatus()),
				e.getPermVersion() == null ? 0L : e.getPermVersion(), e.getLastLoginAt(), e.getCreatedAt());
	}

	private static String escapeLike(String value) {
		return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}

}