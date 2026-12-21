package com.myhub.api.system.user.domain;

/**
 * 用户状态：0 正常，1 禁用（与产品方案一致）。
 */
public enum UserStatus {

	NORMAL(0), DISABLED(1);

	private final int code;

	UserStatus(int code) {
		this.code = code;
	}

	public int code() {
		return code;
	}

	public static UserStatus fromCode(int code) {
		for (UserStatus value : values()) {
			if (value.code == code) {
				return value;
			}
		}
		throw new IllegalArgumentException("unknown user status code: " + code);
	}

}