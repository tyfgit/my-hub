package com.myhub.api.system.auth.domain;

/**
 * 账号登录失败锁定（按用户名：连续 5 次失败锁 15 分钟）。
 */
public interface AccountAttemptLimiter {

	/** 提交登录前检查是否处于锁定期；锁定中抛出 ACCOUNT_LOCKED（A0106，429）。 */
	void assertNotLocked(String username);

	/** 记录一次密码错误；达到阈值后锁定。 */
	void recordFailure(String username);

	/** 登录成功后清零失败计数。 */
	void reset(String username);

}