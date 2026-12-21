package com.myhub.api.system.role.domain;

/**
 * 角色状态：0 启用，1 停用（与产品方案一致）。
 */
public enum RoleStatus {

	ENABLED(0), DISABLED(1);

	private final int code;

	RoleStatus(int code) {
		this.code = code;
	}

	public int code() {
		return code;
	}

	public static RoleStatus fromCode(int code) {
		for (RoleStatus value : values()) {
			if (value.code == code) {
				return value;
			}
		}
		throw new IllegalArgumentException("unknown role status code: " + code);
	}

}