package com.myhub.api.system.auth.domain;

/**
 * 验证码发送渠道（扩展渠道）：邮箱 / 短信。与登录身份 Provider 一一对应。
 */
public enum VerificationChannel {

	EMAIL("email", "email-code", "email"), SMS("sms", "sms-code", "phone");

	private final String code;

	private final String providerCode;

	private final String identityProvider;

	VerificationChannel(String code, String providerCode, String identityProvider) {
		this.code = code;
		this.providerCode = providerCode;
		this.identityProvider = identityProvider;
	}

	public String code() {
		return code;
	}

	/** 对应的登录 Provider 开关名（hub.auth.provider.<code>）。 */
	public String providerCode() {
		return providerCode;
	}

	/** 对应的身份 provider（sys_user_identity.provider）。 */
	public String identityProvider() {
		return identityProvider;
	}

	public static VerificationChannel fromCode(String raw) {
		if (raw == null) {
			throw new IllegalArgumentException("channel is required");
		}
		String value = raw.trim().toLowerCase(java.util.Locale.ROOT);
		for (VerificationChannel channel : values()) {
			if (channel.code.equals(value)) {
				return channel;
			}
		}
		throw new IllegalArgumentException("unknown channel: " + raw);
	}

}