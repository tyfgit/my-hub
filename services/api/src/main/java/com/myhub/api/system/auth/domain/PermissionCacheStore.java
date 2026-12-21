package com.myhub.api.system.auth.domain;

import java.util.Optional;
import java.util.Set;

/**
 * 用户权限码缓存端口（Redis 实现；只做必要缓存，丢了可回源）。
 */
public interface PermissionCacheStore {

	Optional<PermissionCacheEntry> find(Long userId);

	void save(Long userId, long version, Set<String> permissions);

	void evict(Long userId);

}