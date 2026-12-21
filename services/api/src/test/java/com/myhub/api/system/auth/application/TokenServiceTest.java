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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TokenServiceTest {

	@Mock
	private RefreshTokenRepository refreshTokenRepository;

	@Mock
	private SessionStore sessionStore;

	@Mock
	private UserFacade userFacade;

	private AuthProperties properties;

	private TokenService service;

	private final Clock clock = Clock.fixed(Instant.parse("2026-12-21T02:00:00Z"), ZoneId.of("Asia/Shanghai"));

	private final LocalDateTime now = LocalDateTime.of(2026, 12, 21, 10, 0);

	@BeforeEach
	void setUp() {
		properties = new AuthProperties();
		service = new TokenService(properties, refreshTokenRepository, sessionStore, userFacade,
				new SnowflakeIdGenerator(1), clock);
		lenient().when(userFacade.findById(9L))
			.thenReturn(Optional.of(new UserFacade.UserAccount(9L, "Alice", null, "NORMAL", false, 3L, null, null)));
	}

	@Test
	void issue_storesHashedRefreshAndRedisSession() {
		TokenPair pair = service.issue(9L, "ADMIN", "password", "1.1.1.1", "ua", 3L);

		assertThat(pair.accessToken()).isNotBlank();
		assertThat(pair.refreshToken()).isNotBlank();
		assertThat(pair.expiresInSeconds()).isEqualTo(Duration.ofHours(2).toSeconds());

		ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
		verify(refreshTokenRepository).insert(captor.capture());
		RefreshToken saved = captor.getValue();
		assertThat(saved.tokenHash()).isEqualTo(SecureTokens.sha256Hex(pair.refreshToken()));
		assertThat(saved.tokenHash()).isNotEqualTo(pair.refreshToken()).hasSize(64);
		assertThat(saved.expiresAt()).isEqualTo(now.plus(Duration.ofDays(30)));
		assertThat(saved.revokedAt()).isNull();

		ArgumentCaptor<SessionInfo> sessionCaptor = ArgumentCaptor.forClass(SessionInfo.class);
		verify(sessionStore).save(sessionCaptor.capture(), eq(Duration.ofHours(2)));
		assertThat(sessionCaptor.getValue().accessToken()).isEqualTo(pair.accessToken());
		assertThat(sessionCaptor.getValue().clientType()).isEqualTo("ADMIN");
	}

	@Test
	void refresh_success_rotatesOldTokenAndIssuesNewPair() {
		String oldRaw = "old-refresh";
		RefreshToken current = token(100L, "family-1", "ADMIN", null, now.plusDays(1));
		when(refreshTokenRepository.findByTokenHash(SecureTokens.sha256Hex(oldRaw))).thenReturn(Optional.of(current));
		when(refreshTokenRepository.markRotated(eq(100L), anyLong(), eq(now))).thenReturn(true);

		TokenService.RefreshResult result = service.refresh(oldRaw, "1.1.1.1", "ua");

		assertThat(result.userId()).isEqualTo(9L);
		assertThat(result.clientType()).isEqualTo("ADMIN");
		assertThat(result.tokens().refreshToken()).isNotEqualTo(oldRaw);
		verify(refreshTokenRepository).markRotated(eq(100L), anyLong(), eq(now));
		ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
		verify(refreshTokenRepository).insert(captor.capture());
		assertThat(captor.getValue().familyId()).isEqualTo("family-1");
		assertThat(captor.getValue().tokenHash()).isEqualTo(SecureTokens.sha256Hex(result.tokens().refreshToken()));
		assertThat(captor.getValue().id()).isNotEqualTo(100L);
		verify(sessionStore).save(any(SessionInfo.class), eq(Duration.ofHours(2)));
	}

	@Test
	void refresh_replayedToken_revokesWholeFamily() {
		String oldRaw = "replayed";
		RefreshToken revoked = token(100L, "family-1", "ADMIN", now.minusMinutes(5), now.plusDays(1));
		when(refreshTokenRepository.findByTokenHash(SecureTokens.sha256Hex(oldRaw))).thenReturn(Optional.of(revoked));

		assertThatThrownBy(() -> service.refresh(oldRaw, "1.1.1.1", "ua")).isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.REFRESH_TOKEN_INVALID));
		verify(refreshTokenRepository).revokeFamily("family-1", now);
		verify(refreshTokenRepository, never()).insert(any());
		verify(sessionStore, never()).save(any(), any());
	}

	@Test
	void refresh_expiredToken_throwsInvalidWithoutRotation() {
		String oldRaw = "expired";
		RefreshToken expired = token(100L, "family-1", "WEB", null, now.minusSeconds(1));
		when(refreshTokenRepository.findByTokenHash(SecureTokens.sha256Hex(oldRaw))).thenReturn(Optional.of(expired));

		assertThatThrownBy(() -> service.refresh(oldRaw, "1.1.1.1", "ua")).isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.REFRESH_TOKEN_INVALID));
		verify(refreshTokenRepository, never()).markRotated(anyLong(), anyLong(), any());
	}

	@Test
	void refresh_concurrentRotation_failsAndRevokesFamily() {
		String oldRaw = "race";
		RefreshToken current = token(100L, "family-1", "WEB", null, now.plusDays(1));
		when(refreshTokenRepository.findByTokenHash(SecureTokens.sha256Hex(oldRaw))).thenReturn(Optional.of(current));
		when(refreshTokenRepository.markRotated(eq(100L), anyLong(), eq(now))).thenReturn(false);

		assertThatThrownBy(() -> service.refresh(oldRaw, "1.1.1.1", "ua")).isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.REFRESH_TOKEN_INVALID));
		verify(refreshTokenRepository).revokeFamily("family-1", now);
		verify(refreshTokenRepository, never()).insert(any());
	}

	@Test
	void refresh_disabledUser_revokesFamilyAndThrowsAccountDisabled() {
		String oldRaw = "fresh";
		RefreshToken current = token(100L, "family-1", "WEB", null, now.plusDays(1));
		when(refreshTokenRepository.findByTokenHash(SecureTokens.sha256Hex(oldRaw))).thenReturn(Optional.of(current));
		when(userFacade.findById(9L))
			.thenReturn(Optional.of(new UserFacade.UserAccount(9L, "Alice", null, "DISABLED", true, 3L, null, null)));

		assertThatThrownBy(() -> service.refresh(oldRaw, "1.1.1.1", "ua")).isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.ACCOUNT_DISABLED));
		verify(refreshTokenRepository).revokeFamily("family-1", now);
	}

	@Test
	void refresh_unknownToken_throwsInvalid() {
		when(refreshTokenRepository.findByTokenHash(SecureTokens.sha256Hex("nope"))).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.refresh("nope", "1.1.1.1", "ua")).isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.REFRESH_TOKEN_INVALID));
	}

	private static RefreshToken token(Long id, String familyId, String clientType, LocalDateTime revokedAt,
			LocalDateTime expiresAt) {
		return new RefreshToken(id, 9L, "hash", familyId, clientType, "1.1.1.1", "ua", expiresAt, revokedAt, null,
				LocalDateTime.of(2026, 12, 20, 0, 0));
	}

}