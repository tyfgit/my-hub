package com.myhub.api.system.user.domain;

import java.util.Arrays;

/**
 * 登录身份提供方（可扩展 Provider）：新增登录方式只需新增枚举值 + Provider 实现，不改表结构。
 */
public enum IdentityProvider {

	PASSWORD("password"),

	EMAIL("email"),

	PHONE("phone"),

	WECHAT("wechat"),

	QQ("qq");

	private final String code;

	IdentityProvider(String code) {
		this.code = code;
	}

	public String code() {
		return code;
	}

	public static IdentityProvider fromCode(String code) {
		return Arrays.stream(values())
			.filter(p -> p.code.equals(code))
			.findFirst()
			.orElseThrow(() -> new IllegalArgumentException("unknown identity provider: " + code));
	}

}