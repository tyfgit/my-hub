package com.myhub.api.system.auth.infrastructure.verification;

import com.myhub.api.common.Ttl;
import com.myhub.api.system.auth.domain.VerificationChannel;
import com.myhub.api.system.auth.domain.VerificationCodeStore;
import com.myhub.api.system.auth.domain.VerificationResult;
import com.myhub.api.system.auth.domain.VerificationScene;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/**
 * Redis 验证码存储：
 * <ul>
 * <li>{@code hub:code:{channel}:{scene}:{target}} → 6 位验证码，TTL 5 分钟</li>
 * <li>{@code hub:code:cooldown:{channel}:{scene}:{target}} → 发送冷却（60 秒）</li>
 * <li>{@code hub:code:attempts:{channel}:{scene}:{target}} → 错误尝试计数（5 次作废）</li>
 * </ul>
 */
@Component
public class RedisVerificationCodeStore implements VerificationCodeStore {

	private static final Duration CODE_TTL = Duration.ofMinutes(5);

	private static final Duration COOLDOWN_TTL = Duration.ofSeconds(60);

	private static final Duration ATTEMPTS_TTL = Duration.ofMinutes(5);

	/** 原子比较并删除：KEYS[1]=code key，KEYS[2]=attempts key，ARGV[1]=期望验证码，ARGV[2]=最大尝试次数，ARGV[3]=attempts TTL 秒。 */
	private static final DefaultRedisScript<Long> VERIFY_SCRIPT = new DefaultRedisScript<>("""
			local current = redis.call('GET', KEYS[1])
			if not current then
			  return -1
			end
			if current == ARGV[1] then
			  redis.call('DEL', KEYS[1], KEYS[2])
			  return 1
			end
			local attempts = redis.call('INCR', KEYS[2])
			if attempts == 1 then
			  redis.call('EXPIRE', KEYS[2], tonumber(ARGV[3]))
			end
			if attempts >= tonumber(ARGV[2]) then
			  redis.call('DEL', KEYS[1], KEYS[2])
			  return -2
			end
			return 0
			""", Long.class);

	private final StringRedisTemplate redis;

	public RedisVerificationCodeStore(StringRedisTemplate redis) {
		this.redis = redis;
	}

	@Override
	public boolean tryAcquireCooldown(VerificationChannel channel, VerificationScene scene, String target) {
		Boolean ok = redis.opsForValue().setIfAbsent(cooldownKey(channel, scene, target), "1", COOLDOWN_TTL);
		return Boolean.TRUE.equals(ok);
	}

	@Override
	public void releaseCooldown(VerificationChannel channel, VerificationScene scene, String target) {
		redis.delete(cooldownKey(channel, scene, target));
	}

	@Override
	public long incrementCounter(String key, Duration ttl) {
		Long value = redis.opsForValue().increment(key);
		if (value != null && value == 1L) {
			redis.expire(key, ttl);
		}
		return value == null ? 0L : value;
	}

	@Override
	public void save(VerificationChannel channel, VerificationScene scene, String target, String code) {
		redis.opsForValue().set(codeKey(channel, scene, target), code, Ttl.withJitter(CODE_TTL));
		redis.delete(attemptsKey(channel, scene, target));
	}

	@Override
	public VerificationResult verifyAndConsume(VerificationChannel channel, VerificationScene scene, String target,
			String code, int maxAttempts) {
		Long result = redis.execute(VERIFY_SCRIPT, List.of(codeKey(channel, scene, target),
				attemptsKey(channel, scene, target)), code, String.valueOf(maxAttempts),
				String.valueOf(ATTEMPTS_TTL.toSeconds()));
		if (result == null) {
			return VerificationResult.EXPIRED;
		}
		if (result == 1L) {
			return VerificationResult.OK;
		}
		if (result == -2L) {
			return VerificationResult.LOCKED;
		}
		if (result == -1L) {
			return VerificationResult.EXPIRED;
		}
		return VerificationResult.WRONG;
	}

	private static String codeKey(VerificationChannel channel, VerificationScene scene, String target) {
		return "hub:code:%s:%s:%s".formatted(channel.code(), scene.code(), target);
	}

	private static String cooldownKey(VerificationChannel channel, VerificationScene scene, String target) {
		return "hub:code:cooldown:%s:%s:%s".formatted(channel.code(), scene.code(), target);
	}

	private static String attemptsKey(VerificationChannel channel, VerificationScene scene, String target) {
		return "hub:code:attempts:%s:%s:%s".formatted(channel.code(), scene.code(), target);
	}

}