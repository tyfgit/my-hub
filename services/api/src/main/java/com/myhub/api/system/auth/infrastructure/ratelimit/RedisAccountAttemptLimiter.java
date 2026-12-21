package com.myhub.api.system.auth.infrastructure.ratelimit;

import com.myhub.api.common.ErrorCode;
import com.myhub.api.common.RateLimitException;
import com.myhub.api.common.Ttl;
import com.myhub.api.system.auth.domain.AccountAttemptLimiter;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 账号登录失败锁定（Redis）：
 * <ul>
 * <li>{@code hub:auth:fail:{username}} 计数器，TTL 15m（±10% 抖动）</li>
 * <li>连续 5 次失败后写入 {@code hub:auth:lock:{username}}，TTL 15m，期间登录返回 A0106 + Retry-After</li>
 * </ul>
 */
@Component
public class RedisAccountAttemptLimiter implements AccountAttemptLimiter {

	public static final int MAX_FAILURES = 5;

	public static final Duration FAIL_WINDOW = Duration.ofMinutes(15);

	public static final Duration LOCK_DURATION = Duration.ofMinutes(15);

	private static final String FAIL_KEY = "hub:auth:fail:%s";

	private static final String LOCK_KEY = "hub:auth:lock:%s";

	private static final DefaultRedisScript<Long> INCR_WITH_TTL = new DefaultRedisScript<>(
			"local c = redis.call('INCR', KEYS[1]); "
					+ "if c == 1 then redis.call('PEXPIRE', KEYS[1], ARGV[1]) end; return c",
			Long.class);

	private final StringRedisTemplate redis;

	public RedisAccountAttemptLimiter(StringRedisTemplate redis) {
		this.redis = redis;
	}

	@Override
	public void assertNotLocked(String username) {
		Long ttl = redis.getExpire(LOCK_KEY.formatted(username), TimeUnit.SECONDS);
		if (ttl != null && ttl > 0) {
			throw new RateLimitException(ErrorCode.ACCOUNT_LOCKED, ttl);
		}
	}

	@Override
	public void recordFailure(String username) {
		String failKey = FAIL_KEY.formatted(username);
		Long count = redis.execute(INCR_WITH_TTL, List.of(failKey),
				String.valueOf(Ttl.withJitter(FAIL_WINDOW).toMillis()));
		if (count != null && count >= MAX_FAILURES) {
			redis.opsForValue()
				.set(LOCK_KEY.formatted(username), "1", Ttl.withJitter(LOCK_DURATION));
			redis.delete(failKey);
		}
	}

	@Override
	public void reset(String username) {
		redis.delete(FAIL_KEY.formatted(username));
		redis.delete(LOCK_KEY.formatted(username));
	}

}