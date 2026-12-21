package com.myhub.api.system.auth.domain;

/**
 * 验证码存储（Redis）：保存、原子校验并删除、错误计数、发送冷却与限频计数。
 */
public interface VerificationCodeStore {

	/**
	 * 进入冷却期（60s 内不可重发）；返回 true 表示成功占用冷却位。
	 */
	boolean tryAcquireCooldown(VerificationChannel channel, VerificationScene scene, String target);

	/**
	 * 释放冷却（发送失败时回滚）。
	 */
	void releaseCooldown(VerificationChannel channel, VerificationScene scene, String target);

	/**
	 * 限频计数：返回自增后的计数值。
	 */
	long incrementCounter(String key, java.time.Duration ttl);

	/**
	 * 保存验证码（覆盖旧值，重置错误计数）。
	 */
	void save(VerificationChannel channel, VerificationScene scene, String target, String code);

	/**
	 * 原子比较并删除：匹配返回 OK 并删除验证码；不匹配计数 +1，达到上限作废并返回 LOCKED。
	 */
	VerificationResult verifyAndConsume(VerificationChannel channel, VerificationScene scene, String target,
			String code, int maxAttempts);

}