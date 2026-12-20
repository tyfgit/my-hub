package com.myhub.api.system.user.infrastructure.persistence;

import com.myhub.api.common.BaseJpaEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * sys_user_identity JPA 映射。deleted 为 BIGINT（0 正常，删除时写入本行 id）。
 */
@Entity
@Table(name = "sys_user_identity")
public class UserIdentityJpaEntity extends BaseJpaEntity {

	@Id
	@Column(name = "id")
	private Long id;

	@Column(name = "user_id", nullable = false)
	private Long userId;

	@Column(name = "provider", nullable = false, length = 16)
	private String provider;

	@Column(name = "provider_uid", nullable = false, length = 128)
	private String providerUid;

	@Column(name = "credential", length = 255)
	private String credential;

	@Column(name = "verified_at")
	private java.time.LocalDateTime verifiedAt;

	@Version
	@Column(name = "version", nullable = false)
	private Integer version;

	@Column(name = "deleted", nullable = false)
	private Long deleted;

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public Long getUserId() {
		return userId;
	}

	public void setUserId(Long userId) {
		this.userId = userId;
	}

	public String getProvider() {
		return provider;
	}

	public void setProvider(String provider) {
		this.provider = provider;
	}

	public String getProviderUid() {
		return providerUid;
	}

	public void setProviderUid(String providerUid) {
		this.providerUid = providerUid;
	}

	public String getCredential() {
		return credential;
	}

	public void setCredential(String credential) {
		this.credential = credential;
	}

	public java.time.LocalDateTime getVerifiedAt() {
		return verifiedAt;
	}

	public void setVerifiedAt(java.time.LocalDateTime verifiedAt) {
		this.verifiedAt = verifiedAt;
	}

	public Integer getVersion() {
		return version;
	}

	public void setVersion(Integer version) {
		this.version = version;
	}

	public Long getDeleted() {
		return deleted;
	}

	public void setDeleted(Long deleted) {
		this.deleted = deleted;
	}

}