package com.myhub.api.system.auth.domain;

/**
 * 按 IP + 动作的接口限流（同 IP 每分钟 ≤ 10 次登录、≤ 5 次注册）。
 */
public interface RequestRateLimiter {

	/** 计数并校验；超限抛出 RateLimitException（A0103，429 + Retry-After）。 */
	void check(String action, String ip);

}