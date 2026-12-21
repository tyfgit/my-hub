package com.myhub.api.system.auth.infrastructure.ratelimit;

import com.myhub.api.common.ErrorCode;
import com.myhub.api.common.RateLimitException;
import com.myhub.api.system.auth.domain.RequestRateLimiter;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 匿名认证接口 IP 限流（Redis 计数 + Lua 原子设置 TTL）：
 * 登录 10 次/分钟、注册 5 次/分钟，超限返回 429 + Retry-After。
 */
@Component
public class RedisRequestRateLimiter implements RequestRateLimiter {

	private static final String RATE_KEY = "hub:auth:rate:ip:%s:%s";

	private static final Duration WINDOW = Duration.ofMinutes(1);

	private static final Map<String, Integer> LIMITS = Map.of("login", 10, "register", 5);

	private static final int DEFAULT_LIMIT = 20;

	private static final DefaultRedisScript<Long> INCR_WITH_TTL = new DefaultRedisScript<>(
			"local c = redis.call('INCR', KEYS[1]); "
					+ "if c == 1 then redis.call('PEXPIRE', KEYS[1], ARGV[1]) end; return c",
			Long.class);

	private final StringRedisTemplate redis;

	public RedisRequestRateLimiter(StringRedisTemplate redis) {
		this.redis = redis;
	}

	@Override
	public void check(String action, String ip) {
		String key = RATE_KEY.formatted(ip == null ? "unknown" : ip, action);
		Long count = redis.execute(INCR_WITH_TTL, List.of(key), String.valueOf(WINDOW.toMillis()));
		int limit = LIMITS.getOrDefault(action, DEFAULT_LIMIT);
		if (count != null && count > limit) {
			Long ttl = redis.getExpire(key, TimeUnit.SECONDS);
			throw new RateLimitException(ErrorCode.RATE_LIMITED, ttl == null ? 60 : ttl);
		}
	}

}