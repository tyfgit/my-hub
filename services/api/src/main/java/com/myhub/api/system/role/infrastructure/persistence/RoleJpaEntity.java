package com.myhub.api.system.role.infrastructure.persistence;

import com.myhub.api.common.BaseJpaEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * sys_role JPA 映射。
 */
@Entity
@Table(name = "sys_role")
public class RoleJpaEntity extends BaseJpaEntity {

	@Id
	@Column(name = "id")
	private Long id;

	@Column(name = "code", nullable = false, length = 64)
	private String code;

	@Column(name = "name", nullable = false, length = 64)
	private String name;

	@Column(name = "data_scope", nullable = false)
	private Byte dataScope;

	@Column(name = "builtin", nullable = false)
	private Byte builtin;

	@Column(name = "status", nullable = false)
	private Byte status;

	@Column(name = "remark", length = 255)
	private String remark;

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

	public String getCode() {
		return code;
	}

	public void setCode(String code) {
		this.code = code;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public Byte getDataScope() {
		return dataScope;
	}

	public void setDataScope(Byte dataScope) {
		this.dataScope = dataScope;
	}

	public Byte getBuiltin() {
		return builtin;
	}

	public void setBuiltin(Byte builtin) {
		this.builtin = builtin;
	}

	public Byte getStatus() {
		return status;
	}

	public void setStatus(Byte status) {
		this.status = status;
	}

	public String getRemark() {
		return remark;
	}

	public void setRemark(String remark) {
		this.remark = remark;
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