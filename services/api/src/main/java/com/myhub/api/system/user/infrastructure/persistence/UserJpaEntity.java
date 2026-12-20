package com.myhub.api.system.user.infrastructure.persistence;

import com.myhub.api.common.BaseJpaEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * sys_user JPA 映射。
 */
@Entity
@Table(name = "sys_user")
public class UserJpaEntity extends BaseJpaEntity {

	@Id
	@Column(name = "id")
	private Long id;

	@Column(name = "nickname", nullable = false, length = 64)
	private String nickname;

	@Column(name = "avatar_url", length = 512)
	private String avatarUrl;

	@Column(name = "status", nullable = false)
	private Byte status;

	@Column(name = "perm_version", nullable = false)
	private Long permVersion;

	@Column(name = "last_login_at")
	private java.time.LocalDateTime lastLoginAt;

	@Version
	@Column(name = "version", nullable = false)
	private Integer version;

	@Column(name = "deleted", nullable = false)
	private Byte deleted;

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public String getNickname() {
		return nickname;
	}

	public void setNickname(String nickname) {
		this.nickname = nickname;
	}

	public String getAvatarUrl() {
		return avatarUrl;
	}

	public void setAvatarUrl(String avatarUrl) {
		this.avatarUrl = avatarUrl;
	}

	public Byte getStatus() {
		return status;
	}

	public void setStatus(Byte status) {
		this.status = status;
	}

	public Long getPermVersion() {
		return permVersion;
	}

	public void setPermVersion(Long permVersion) {
		this.permVersion = permVersion;
	}

	public java.time.LocalDateTime getLastLoginAt() {
		return lastLoginAt;
	}

	public void setLastLoginAt(java.time.LocalDateTime lastLoginAt) {
		this.lastLoginAt = lastLoginAt;
	}

	public Integer getVersion() {
		return version;
	}

	public void setVersion(Integer version) {
		this.version = version;
	}

	public Byte getDeleted() {
		return deleted;
	}

	public void setDeleted(Byte deleted) {
		this.deleted = deleted;
	}

}