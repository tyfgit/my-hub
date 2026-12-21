package com.myhub.api.system.auth.domain;

import java.util.Optional;

/**
 * OAuth state 存储（Redis，5 分钟 TTL，一次性消费）。
 */
public interface OAuthStateStore {

	void save(String state, OAuthState payload, java.time.Duration ttl);

	Optional<OAuthState> consume(String state);

}