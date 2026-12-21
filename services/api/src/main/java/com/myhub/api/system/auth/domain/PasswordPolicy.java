package com.myhub.api.system.auth.domain;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;

import java.util.Locale;
import java.util.Set;

/**
 * 密码策略（P0 安全基线）：8–64 位、含字母与数字、不含空白、不在弱密码表。
 * 用户名规则：4–32 位小写字母/数字/下划线（注册时先小写归一）。
 */
public final class PasswordPolicy {

	public static final int MIN_LENGTH = 8;

	public static final int MAX_LENGTH = 64;

	public static final String USERNAME_REGEX = "^[a-z0-9_]{4,32}$";

	private static final Set<String> WEAK_PASSWORDS = Set.of("12345678", "123456789", "1234567890", "password",
			"password1", "password123", "qwerty123", "qwertyuiop", "11111111", "88888888", "abc12345", "a1234567",
			"abcdefgh", "admin123", "letmein1", "iloveyou", "welcome1", "passw0rd", "1q2w3e4r", "1qaz2wsx");

	private PasswordPolicy() {
	}

	public static String normalizeUsername(String raw) {
		if (raw == null) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "用户名不能为空");
		}
		return raw.trim().toLowerCase(Locale.ROOT);
	}

	/** 校验用户名格式；返回归一化后的值。 */
	public static String validateUsername(String raw) {
		String normalized = normalizeUsername(raw);
		if (!normalized.matches(USERNAME_REGEX)) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "用户名需为 4–32 位小写字母、数字或下划线");
		}
		return normalized;
	}

	/** 校验密码强度；不合法抛出 WEAK_PASSWORD。 */
	public static void validate(String raw) {
		if (raw == null || raw.length() < MIN_LENGTH) {
			throw new BusinessException(ErrorCode.WEAK_PASSWORD, "密码长度需为 8–64 位");
		}
		if (raw.length() > MAX_LENGTH) {
			throw new BusinessException(ErrorCode.WEAK_PASSWORD, "密码长度需为 8–64 位");
		}
		if (raw.chars().anyMatch(Character::isWhitespace)) {
			throw new BusinessException(ErrorCode.WEAK_PASSWORD, "密码不能包含空白字符");
		}
		boolean hasLetter = raw.chars().anyMatch(Character::isLetter);
		boolean hasDigit = raw.chars().anyMatch(Character::isDigit);
		if (!hasLetter || !hasDigit) {
			throw new BusinessException(ErrorCode.WEAK_PASSWORD, "密码需同时包含字母和数字");
		}
		if (WEAK_PASSWORDS.contains(raw.toLowerCase(Locale.ROOT))) {
			throw new BusinessException(ErrorCode.WEAK_PASSWORD, "密码过于简单，请更换更复杂的密码");
		}
	}

}