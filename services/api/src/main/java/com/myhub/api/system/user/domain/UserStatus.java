package com.myhub.api.system.user.domain;

/**
 * 用户状态：1 正常，0 禁用。
 */
public enum UserStatus {

	NORMAL(1), DISABLED(0);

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