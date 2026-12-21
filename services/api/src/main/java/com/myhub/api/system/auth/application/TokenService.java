package com.myhub.api.system.auth.application;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.common.SecureTokens;
import com.myhub.api.common.SnowflakeIdGenerator;
import com.myhub.api.system.auth.domain.RefreshToken;
import com.myhub.api.system.auth.domain.RefreshTokenRepository;
import com.myhub.api.system.auth.domain.SessionInfo;
import com.myhub.api.system.auth.domain.SessionStore;
import com.myhub.api.system.user.application.UserFacade;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 令牌与会话服务：
 * <ul>
 * <li>access token：32 字节随机串，只存 Redis 会话（TTL 2h 滑动续期）</li>
 * <li>refresh token：32 字节随机串，MySQL 只存 SHA-256 摘要，一次性轮换；检测到重放则吊销整族</li>
 * <li>同端重复登录踢旧会话（SESSION key 覆盖 + 旧 key 删除）</li>
 * </ul>
 */
@Service
public class TokenService {

	/** 刷新结果：新令牌对 + 所属用户与客户端类型。 */
	public record RefreshResult(TokenPair tokens, Long userId, String clientType) {
	}

	private final AuthProperties properties;

	private final RefreshTokenRepository refreshTokenRepository;

	private final SessionStore sessionStore;

	private final UserFacade userFacade;

	private final SnowflakeIdGenerator idGenerator;

	private final Clock clock;

	public TokenService(AuthProperties properties, RefreshTokenRepository refreshTokenRepository,
			SessionStore sessionStore, UserFacade userFacade, SnowflakeIdGenerator idGenerator, Clock clock) {
		this.properties = properties;
		this.refreshTokenRepository = refreshTokenRepository;
		this.sessionStore = sessionStore;
		this.userFacade = userFacade;
		this.idGenerator = idGenerator;
		this.clock = clock;
	}

	/**
	 * 登录成功后签发 access + refresh。
	 */
	@Transactional
	public TokenPair issue(Long userId, String clientType, String loginType, String ip, String ua,
			long permVersion) {
		LocalDateTime now = LocalDateTime.now(clock);
		String accessToken = SecureTokens.randomToken();
		String refreshRaw = SecureTokens.randomToken();
		refreshTokenRepository.insert(new RefreshToken(idGenerator.nextId(), userId, SecureTokens.sha256Hex(refreshRaw),
				SecureTokens.uuid(), clientType, truncate(ip, 45), truncate(ua, 512),
				now.plus(properties.getRefreshTokenTtl()), null, null, now));
		sessionStore.save(new SessionInfo(userId, clientType, loginType, truncate(ip, 45), truncate(ua, 512),
				permVersion, now.atZone(java.time.ZoneId.of("Asia/Shanghai")).toInstant().toEpochMilli(), accessToken),
				properties.getAccessTokenTtl());
		return new TokenPair(accessToken, refreshRaw, properties.getAccessTokenTtl().toSeconds());
	}

	/**
	 * 刷新令牌轮换：旧令牌一次性失效；重放（已吊销/已轮换）吊销整族。
	 */
	@Transactional
	public RefreshResult refresh(String rawRefreshToken, String ip, String ua) {
		if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
			throw new BusinessException(ErrorCode.REFRESH_TOKEN_INVALID);
		}
		LocalDateTime now = LocalDateTime.now(clock);
		RefreshToken current = refreshTokenRepository.findByTokenHash(SecureTokens.sha256Hex(rawRefreshToken))
			.orElseThrow(() -> new BusinessException(ErrorCode.REFRESH_TOKEN_INVALID));
		if (current.isRevoked()) {
			// 重放检测：已轮换/已吊销的令牌再次出现 → 吊销整族
			refreshTokenRepository.revokeFamily(current.familyId(), now);
			throw new BusinessException(ErrorCode.REFRESH_TOKEN_INVALID);
		}
		if (current.isExpired(now)) {
			throw new BusinessException(ErrorCode.REFRESH_TOKEN_INVALID);
		}
		UserFacade.UserAccount user = userFacade.findById(current.userId())
			.orElseThrow(() -> new BusinessException(ErrorCode.REFRESH_TOKEN_INVALID));
		if (user.disabled()) {
			refreshTokenRepository.revokeFamily(current.familyId(), now);
			throw new BusinessException(ErrorCode.ACCOUNT_DISABLED);
		}

		Long newId = idGenerator.nextId();
		if (!refreshTokenRepository.markRotated(current.id(), newId, now)) {
			// 并发轮换竞争失败：视为重放，吊销整族
			refreshTokenRepository.revokeFamily(current.familyId(), now);
			throw new BusinessException(ErrorCode.REFRESH_TOKEN_INVALID);
		}
		String newRaw = SecureTokens.randomToken();
		refreshTokenRepository.insert(new RefreshToken(newId, current.userId(), SecureTokens.sha256Hex(newRaw),
				current.familyId(), current.clientType(), truncate(ip, 45), truncate(ua, 512),
				now.plus(properties.getRefreshTokenTtl()), null, null, now));

		String accessToken = SecureTokens.randomToken();
		sessionStore.save(new SessionInfo(current.userId(), current.clientType(), "refresh", truncate(ip, 45),
				truncate(ua, 512), user.permVersion(),
				now.atZone(java.time.ZoneId.of("Asia/Shanghai")).toInstant().toEpochMilli(), accessToken),
				properties.getAccessTokenTtl());
		return new RefreshResult(new TokenPair(accessToken, newRaw, properties.getAccessTokenTtl().toSeconds()),
				current.userId(), current.clientType());
	}

	/**
	 * 注销当前会话并吊销当前端全部刷新令牌。
	 */
	@Transactional
	public void logout(Long userId, String clientType, String accessToken) {
		if (accessToken != null && !accessToken.isBlank()) {
			sessionStore.remove(accessToken);
		}
		refreshTokenRepository.revokeByUserAndClient(userId, clientType, LocalDateTime.now(clock));
	}

	/**
	 * 强制某用户某端下线（管理端）：删 Redis 会话 + 吊销该端刷新令牌。
	 */
	@Transactional
	public void kickClient(Long userId, String clientType) {
		sessionStore.removeUserSession(userId, clientType);
		refreshTokenRepository.revokeByUserAndClient(userId, clientType, LocalDateTime.now(clock));
	}

	/**
	 * 吊销用户全部会话（禁用 / 删除账号时即时生效）。
	 */
	@Transactional
	public void kickAll(Long userId) {
		sessionStore.removeAllUserSessions(userId);
		refreshTokenRepository.revokeAllByUser(userId, LocalDateTime.now(clock));
	}

	/**
	 * 改密后吊销该用户其他端会话与刷新令牌（保留当前端）。
	 */
	@Transactional
	public void revokeOtherSessions(Long userId, String currentClientType, String currentAccessToken) {
		for (SessionInfo s : sessionStore.listUserSessions(userId)) {
			if (!s.accessToken().equals(currentAccessToken)) {
				sessionStore.remove(s.accessToken());
			}
		}
		refreshTokenRepository.revokeAllExceptClient(userId, currentClientType, LocalDateTime.now(clock));
	}

	/**
	 * 会话滑动续期后更新权限版本（权限变更即时生效）。
	 */
	public void updateSessionPermVersion(SessionInfo session, long permVersion) {
		sessionStore.save(session.withPermVersion(permVersion), properties.getAccessTokenTtl());
	}

	public Duration accessTokenTtl() {
		return properties.getAccessTokenTtl();
	}

	private static String truncate(String v, int max) {
		if (v == null) {
			return null;
		}
		return v.length() <= max ? v : v.substring(0, max);
	}

}