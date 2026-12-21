package com.myhub.api.system.auth.infrastructure.oauth;

import com.myhub.api.system.auth.domain.OAuthState;
import com.myhub.api.system.auth.domain.OAuthStateStore;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.Optional;

/**
 * OAuth state 存储：{@code hub:oauth:state:{state}} → JSON（provider/clientType/redirectUri/scene/bindUserId），TTL 5 分钟，一次性消费。
 */
@Component
public class RedisOAuthStateStore implements OAuthStateStore {

	private static final Logger log = LoggerFactory.getLogger(RedisOAuthStateStore.class);

	private static final String KEY = "hub:oauth:state:%s";

	private final StringRedisTemplate redis;

	private final JsonMapper jsonMapper;

	public RedisOAuthStateStore(StringRedisTemplate redis, JsonMapper jsonMapper) {
		this.redis = redis;
		this.jsonMapper = jsonMapper;
	}

	@Override
	public void save(String state, OAuthState payload, Duration ttl) {
		redis.opsForValue().set(KEY.formatted(state), jsonMapper.writeValueAsString(payload), ttl);
	}

	@Override
	public Optional<OAuthState> consume(String state) {
		if (state == null || state.isBlank()) {
			return Optional.empty();
		}
		String json = redis.opsForValue().getAndDelete(KEY.formatted(state));
		if (json == null) {
			return Optional.empty();
		}
		try {
			return Optional.of(jsonMapper.readValue(json, OAuthState.class));
		}
		catch (RuntimeException ex) {
			log.warn("invalid oauth state payload: {}", ex.getMessage());
			return Optional.empty();
		}
	}

}