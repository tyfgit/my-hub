package com.myhub.api.common;

/**
 * 敏感信息脱敏工具：日志、审计表与接口出参一律使用脱敏后的值。
 */
public final class MaskingUtils {

	private MaskingUtils() {
	}

	/** 138****1234；过短号码一律打码。 */
	public static String maskPhone(String phone) {
		if (phone == null || phone.isBlank()) {
			return "";
		}
		String p = phone.trim();
		if (p.length() < 7) {
			return "*".repeat(p.length());
		}
		return p.substring(0, 3) + "****" + p.substring(p.length() - 4);
	}

	/** ab***@example.com：本地部分保留前两位；本地部分不足 3 位时只保留第一位。 */
	public static String maskEmail(String email) {
		if (email == null || email.isBlank()) {
			return "";
		}
		String e = email.trim();
		int at = e.indexOf('@');
		if (at <= 0) {
			return maskGeneric(e);
		}
		String local = e.substring(0, at);
		String domain = e.substring(at);
		if (local.length() <= 1) {
			return "*" + domain;
		}
		int keep = local.length() <= 3 ? 1 : 2;
		return local.substring(0, keep) + "***" + domain;
	}

	/** 用户名等通用标识：保留前 2 位，其余打码。 */
	public static String maskGeneric(String value) {
		if (value == null || value.isBlank()) {
			return "";
		}
		String v = value.trim();
		if (v.length() <= 2) {
			return "*".repeat(v.length());
		}
		return v.substring(0, 2) + "***";
	}

}