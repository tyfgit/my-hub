package com.myhub.api.system.auth.domain;

/**
 * 登录会话（存 Redis，JSON 序列化）。accessToken 仅由 Redis 持有，不落库。
 */
public record SessionInfo(Long userId, String clientType, String loginType, String ip, String ua, long permVersion,
		long loginAtEpochMs, String accessToken) {

	public SessionInfo withPermVersion(long newPermVersion) {
		return new SessionInfo(userId, clientType, loginType, ip, ua, newPermVersion, loginAtEpochMs, accessToken);
	}

}