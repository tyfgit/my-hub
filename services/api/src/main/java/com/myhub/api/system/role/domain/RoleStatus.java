package com.myhub.api.system.role.domain;

/**
 * 角色状态：1 启用，0 停用。
 */
public enum RoleStatus {

	ENABLED(1), DISABLED(0);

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