package com.myhub.api.system.role.domain;

import java.time.LocalDateTime;

/**
 * 角色（纯 Java 领域对象）。
 */
public record Role(Long id, String code, String name, int dataScope, boolean builtin, RoleStatus status,
		String remark, LocalDateTime createdAt) {

	public static final int DATA_SCOPE_ALL = 1;

	public static final String SUPER_ADMIN_CODE = "SUPER_ADMIN";

	public boolean enabled() {
		return status == RoleStatus.ENABLED;
	}

}