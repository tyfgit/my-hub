package com.myhub.api.system.auth.domain;

/**
 * 验证码使用场景：登录 / 绑定 / 解绑二次确认。
 */
public enum VerificationScene {

	LOGIN("login"), BIND("bind"), UNBIND("unbind");

	private final String code;

	VerificationScene(String code) {
		this.code = code;
	}

	public String code() {
		return code;
	}

	public static VerificationScene fromCode(String raw) {
		if (raw == null || raw.isBlank()) {
			return LOGIN;
		}
		String value = raw.trim().toLowerCase(java.util.Locale.ROOT);
		for (VerificationScene scene : values()) {
			if (scene.code.equals(value)) {
				return scene;
			}
		}
		throw new IllegalArgumentException("unknown scene: " + raw);
	}

}