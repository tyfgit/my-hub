package com.myhub.api.common;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/**
 * 随机令牌与哈希工具：access/refresh token 使用密码学安全随机数（Java 21 SecureRandom 的 DRBG 实现）。
 */
public final class SecureTokens {

	private static final SecureRandom RANDOM = new SecureRandom();

	private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();

	private SecureTokens() {
	}

	/** 32 字节随机串 → 43 位 Base64URL（无填充）。 */
	public static String randomToken() {
		byte[] bytes = new byte[32];
		RANDOM.nextBytes(bytes);
		return URL_ENCODER.encodeToString(bytes);
	}

	/** 6 位数字验证码（SecureRandom，避免可预测）。 */
	public static String randomDigits6() {
		return String.format("%06d", RANDOM.nextInt(1_000_000));
	}

	public static String sha256Hex(String raw) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("SHA-256 not available", ex);
		}
	}

	public static String uuid() {
		return UUID.randomUUID().toString();
	}

}