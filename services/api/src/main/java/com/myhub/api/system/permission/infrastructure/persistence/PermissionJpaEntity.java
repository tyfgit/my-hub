package com.myhub.api.system.permission.infrastructure.persistence;

import com.myhub.api.common.BaseJpaEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * sys_permission JPA 映射。
 */
@Entity
@Table(name = "sys_permission")
public class PermissionJpaEntity extends BaseJpaEntity {

	@Id
	@Column(name = "id")
	private Long id;

	@Column(name = "parent_id", nullable = false)
	private Long parentId;

	@Column(name = "type", nullable = false, length = 8)
	private String type;

	@Column(name = "code", nullable = false, length = 64)
	private String code;

	@Column(name = "name", nullable = false, length = 64)
	private String name;

	@Column(name = "path", length = 255)
	private String path;

	@Column(name = "component", length = 128)
	private String component;

	@Column(name = "icon", length = 64)
	private String icon;

	@Column(name = "sort", nullable = false)
	private Integer sort;

	@Column(name = "status", nullable = false)
	private Byte status;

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

	public Long getParentId() {
		return parentId;
	}

	public void setParentId(Long parentId) {
		this.parentId = parentId;
	}

	public String getType() {
		return type;
	}

	public void setType(String type) {
		this.type = type;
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

	public String getPath() {
		return path;
	}

	public void setPath(String path) {
		this.path = path;
	}

	public String getComponent() {
		return component;
	}

	public void setComponent(String component) {
		this.component = component;
	}

	public String getIcon() {
		return icon;
	}

	public void setIcon(String icon) {
		this.icon = icon;
	}

	public Integer getSort() {
		return sort;
	}

	public void setSort(Integer sort) {
		this.sort = sort;
	}

	public Byte getStatus() {
		return status;
	}

	public void setStatus(Byte status) {
		this.status = status;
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