package com.myhub.api.system.permission.domain;

import java.time.LocalDateTime;

/**
 * 权限（树形：菜单 - 按钮/接口）。
 */
public record Permission(Long id, Long parentId, PermissionType type, String code, String name, String path,
		String component, String icon, int sort, boolean enabled, LocalDateTime createdAt) {

	public boolean root() {
		return parentId == null || parentId == 0L;
	}

}