package com.myhub.api.system.user.domain;

import java.time.LocalDateTime;

/**
 * 用户聚合根（纯 Java，不含框架依赖）。
 */
public final class User {

	private final Long id;

	private final String nickname;

	private final String avatarUrl;

	private final UserStatus status;

	private final long permVersion;

	private final LocalDateTime lastLoginAt;

	private final LocalDateTime createdAt;

	public User(Long id, String nickname, String avatarUrl, UserStatus status, long permVersion,
			LocalDateTime lastLoginAt, LocalDateTime createdAt) {
		this.id = id;
		this.nickname = nickname;
		this.avatarUrl = avatarUrl;
		this.status = status;
		this.permVersion = permVersion;
		this.lastLoginAt = lastLoginAt;
		this.createdAt = createdAt;
	}

	public static User newUser(Long id, String nickname) {
		return new User(id, nickname, null, UserStatus.NORMAL, 0L, null, null);
	}

	public Long id() {
		return id;
	}

	public String nickname() {
		return nickname;
	}

	public String avatarUrl() {
		return avatarUrl;
	}

	public UserStatus status() {
		return status;
	}

	public long permVersion() {
		return permVersion;
	}

	public LocalDateTime lastLoginAt() {
		return lastLoginAt;
	}

	public LocalDateTime createdAt() {
		return createdAt;
	}

	public boolean isDisabled() {
		return status == UserStatus.DISABLED;
	}

}