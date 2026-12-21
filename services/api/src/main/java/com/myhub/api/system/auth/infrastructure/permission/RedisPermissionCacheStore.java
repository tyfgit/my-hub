package com.myhub.api.system.auth.infrastructure.permission;

import com.myhub.api.system.auth.domain.PermissionCacheEntry;
import com.myhub.api.system.auth.domain.PermissionCacheStore;
import com.myhub.api.common.Ttl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.Optional;
import java.util.Set;

/**
 * Redis 权限缓存：{@code hub:perm:user:{userId}} → JSON（version + 权限码集合），TTL 30m（±10% 抖动）。
 * 命中需版本号与 sys_user.perm_version 一致，否则回源重算。
 */
@Component
public class RedisPermissionCacheStore implements PermissionCacheStore {

	private static final Logger log = LoggerFactory.getLogger(RedisPermissionCacheStore.class);

	private static final String KEY_TEMPLATE = "hub:perm:user:%s";

	private static final Duration TTL = Duration.ofMinutes(30);

	private final StringRedisTemplate redis;

	private final JsonMapper jsonMapper;

	public RedisPermissionCacheStore(StringRedisTemplate redis, JsonMapper jsonMapper) {
		this.redis = redis;
		this.jsonMapper = jsonMapper;
	}

	@Override
	public Optional<PermissionCacheEntry> find(Long userId) {
		if (userId == null) {
			return Optional.empty();
		}
		try {
			String json = redis.opsForValue().get(KEY_TEMPLATE.formatted(userId));
			if (json == null) {
				return Optional.empty();
			}
			return Optional.ofNullable(jsonMapper.readValue(json, PermissionCacheEntry.class));
		}
		catch (RuntimeException ex) {
			log.warn("failed to read permission cache: {}", ex.getClass().getSimpleName());
			return Optional.empty();
		}
	}

	@Override
	public void save(Long userId, long version, Set<String> permissions) {
		if (userId == null) {
			return;
		}
		try {
			Set<String> codes = permissions == null ? Set.of() : permissions;
			String json = jsonMapper.writeValueAsString(new PermissionCacheEntry(version, codes));
			redis.opsForValue().set(KEY_TEMPLATE.formatted(userId), json, Ttl.withJitter(TTL));
		}
		catch (RuntimeException ex) {
			// 缓存写失败不影响鉴权正确性
			log.warn("failed to write permission cache: {}", ex.getClass().getSimpleName());
		}
	}

	@Override
	public void evict(Long userId) {
		if (userId == null) {
			return;
		}
		try {
			redis.delete(KEY_TEMPLATE.formatted(userId));
		}
		catch (RuntimeException ex) {
			log.warn("failed to evict permission cache: {}", ex.getClass().getSimpleName());
		}
	}

}