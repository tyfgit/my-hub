package com.myhub.api.system.auth.application;

/**
 * 令牌对：accessToken 存 Redis 会话，refreshToken 仅存 MySQL 摘要。
 */
public record TokenPair(String accessToken, String refreshToken, long expiresInSeconds, String tokenType) {

	public static final String BEARER = "Bearer";

	public TokenPair(String accessToken, String refreshToken, long expiresInSeconds) {
		this(accessToken, refreshToken, expiresInSeconds, BEARER);
	}

}