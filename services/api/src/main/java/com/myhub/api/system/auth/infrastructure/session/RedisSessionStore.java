package com.myhub.api.system.auth.infrastructure.session;

import com.myhub.api.common.Ttl;
import com.myhub.api.system.auth.application.AuthProperties;
import com.myhub.api.system.auth.domain.SessionInfo;
import com.myhub.api.system.auth.domain.SessionStore;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Redis 会话存储：
 * <ul>
 * <li>{@code hub:auth:session:{accessToken}} → 会话 JSON，TTL = accessTokenTtl（±10% 抖动），命中时滑动续期</li>
 * <li>{@code hub:auth:user-sessions:{userId}} → HASH(clientType → 会话 JSON)，TTL 48h（±10% 抖动）</li>
 * </ul>
 * 同一用户同一端再次登录会踢掉旧会话。Redis 整体丢失时仅表现为需重新登录，不影响业务事实。
 */
@Component
public class RedisSessionStore implements SessionStore {

	private static final Logger log = LoggerFactory.getLogger(RedisSessionStore.class);

	private static final String SESSION_KEY = "hub:auth:session:%s";

	private static final String USER_SESSIONS_KEY = "hub:auth:user-sessions:%s";

	private static final Duration USER_SESSIONS_TTL = Duration.ofHours(48);

	private final StringRedisTemplate redis;

	private final JsonMapper jsonMapper;

	private final AuthProperties properties;

	public RedisSessionStore(StringRedisTemplate redis, JsonMapper jsonMapper, AuthProperties properties) {
		this.redis = redis;
		this.jsonMapper = jsonMapper;
		this.properties = properties;
	}

	@Override
	public void save(SessionInfo session, Duration accessTokenTtl) {
		String userKey = USER_SESSIONS_KEY.formatted(session.userId());
		Object existing = redis.opsForHash().get(userKey, session.clientType());
		if (existing != null) {
			parse(existing.toString()).ifPresent(old -> {
				if (!old.accessToken().equals(session.accessToken())) {
					redis.delete(SESSION_KEY.formatted(old.accessToken()));
				}
			});
		}
		String json = jsonMapper.writeValueAsString(session);
		redis.opsForValue().set(SESSION_KEY.formatted(session.accessToken()), json, Ttl.withJitter(accessTokenTtl));
		redis.opsForHash().put(userKey, session.clientType(), json);
		redis.expire(userKey, Ttl.withJitter(USER_SESSIONS_TTL));
	}

	@Override
	public Optional<SessionInfo> find(String accessToken) {
		if (accessToken == null || accessToken.isBlank()) {
			return Optional.empty();
		}
		String key = SESSION_KEY.formatted(accessToken);
		String json = redis.opsForValue().get(key);
		if (json == null) {
			return Optional.empty();
		}
		Optional<SessionInfo> parsed = parse(json);
		parsed.ifPresent(s -> redis.expire(key, Ttl.withJitter(properties.getAccessTokenTtl())));
		return parsed;
	}

	@Override
	public void remove(String accessToken) {
		if (accessToken == null || accessToken.isBlank()) {
			return;
		}
		String key = SESSION_KEY.formatted(accessToken);
		String json = redis.opsForValue().get(key);
		redis.delete(key);
		if (json == null) {
			return;
		}
		parse(json).ifPresent(s -> {
			String userKey = USER_SESSIONS_KEY.formatted(s.userId());
			Object current = redis.opsForHash().get(userKey, s.clientType());
			if (current != null && accessToken.equals(parse(current.toString()).map(SessionInfo::accessToken).orElse(null))) {
				redis.opsForHash().delete(userKey, s.clientType());
			}
		});
	}

	@Override
	public void removeUserSession(Long userId, String clientType) {
		String userKey = USER_SESSIONS_KEY.formatted(userId);
		Object current = redis.opsForHash().get(userKey, clientType);
		if (current != null) {
			parse(current.toString()).ifPresent(s -> redis.delete(SESSION_KEY.formatted(s.accessToken())));
		}
		redis.opsForHash().delete(userKey, clientType);
	}

	@Override
	public List<String> removeAllUserSessions(Long userId) {
		String userKey = USER_SESSIONS_KEY.formatted(userId);
		List<SessionInfo> sessions = listUserSessions(userId);
		List<String> clientTypes = new ArrayList<>();
		for (SessionInfo s : sessions) {
			redis.delete(SESSION_KEY.formatted(s.accessToken()));
			clientTypes.add(s.clientType());
		}
		redis.delete(userKey);
		return clientTypes;
	}

	@Override
	public List<SessionInfo> listUserSessions(Long userId) {
		String userKey = USER_SESSIONS_KEY.formatted(userId);
		List<Object> values = redis.opsForHash().values(userKey);
		List<SessionInfo> result = new ArrayList<>();
		for (Object v : values) {
			if (v != null) {
				parse(v.toString()).ifPresent(result::add);
			}
		}
		return result;
	}

	private Optional<SessionInfo> parse(String json) {
		try {
			return Optional.ofNullable(jsonMapper.readValue(json, SessionInfo.class));
		}
		catch (RuntimeException ex) {
			log.warn("failed to parse session json: {}", ex.getClass().getSimpleName());
			return Optional.empty();
		}
	}

}