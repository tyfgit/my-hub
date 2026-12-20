package com.myhub.api.system.user.domain;

import java.time.LocalDateTime;

/**
 * 用户登录身份：一个用户可绑定多种 provider（用户名密码 / 邮箱 / 手机号 / 微信 / QQ）。
 */
public final class UserIdentity {

	private final Long id;

	private final Long userId;

	private final IdentityProvider provider;

	private final String providerUid;

	private final String credential;

	private final LocalDateTime verifiedAt;

	private final LocalDateTime createdAt;

	public UserIdentity(Long id, Long userId, IdentityProvider provider, String providerUid, String credential,
			LocalDateTime verifiedAt, LocalDateTime createdAt) {
		this.id = id;
		this.userId = userId;
		this.provider = provider;
		this.providerUid = providerUid;
		this.credential = credential;
		this.verifiedAt = verifiedAt;
		this.createdAt = createdAt;
	}

	public static UserIdentity newIdentity(Long id, Long userId, IdentityProvider provider, String providerUid,
			String credential, LocalDateTime verifiedAt) {
		return new UserIdentity(id, userId, provider, providerUid, credential, verifiedAt, null);
	}

	public Long id() {
		return id;
	}

	public Long userId() {
		return userId;
	}

	public IdentityProvider provider() {
		return provider;
	}

	public String providerUid() {
		return providerUid;
	}

	public String credential() {
		return credential;
	}

	public LocalDateTime verifiedAt() {
		return verifiedAt;
	}

	public LocalDateTime createdAt() {
		return createdAt;
	}

	public boolean hasCredential() {
		return credential != null && !credential.isBlank();
	}

}