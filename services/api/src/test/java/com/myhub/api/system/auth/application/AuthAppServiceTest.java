package com.myhub.api.system.auth.application;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.common.RateLimitException;
import com.myhub.api.common.SecureTokens;
import com.myhub.api.common.SnowflakeIdGenerator;
import com.myhub.api.system.auth.domain.AccountAttemptLimiter;
import com.myhub.api.system.auth.domain.RefreshToken;
import com.myhub.api.system.auth.domain.RefreshTokenRepository;
import com.myhub.api.system.auth.domain.RequestRateLimiter;
import com.myhub.api.system.auth.domain.SessionInfo;
import com.myhub.api.system.auth.domain.SessionStore;
import com.myhub.api.system.user.application.UserFacade;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthAppServiceTest {

	@Mock
	private UserFacade userFacade;

	@Mock
	private PasswordEncoder passwordEncoder;

	@Mock
	private TokenService tokenService;

	@Mock
	private SessionAuthenticator sessionAuthenticator;

	@Mock
	private SessionStore sessionStore;

	@Mock
	private AccountAttemptLimiter attemptLimiter;

	@Mock
	private RequestRateLimiter rateLimiter;

	@Mock
	private LoginLogService loginLogService;

	private AuthProperties properties;

	private AuthAppService service;

	private final Clock clock = Clock.fixed(Instant.parse("2026-12-21T02:00:00Z"), ZoneId.of("Asia/Shanghai"));

	@BeforeEach
	void setUp() {
		properties = new AuthProperties();
		service = new AuthAppService(properties, userFacade, passwordEncoder, tokenService, sessionAuthenticator,
				sessionStore, attemptLimiter, rateLimiter, loginLogService, clock);
		lenient().when(userFacade.findPasswordHash(anyLong())).thenReturn(Optional.of("old-hash"));
		lenient().when(passwordEncoder.matches(eq("OldPassw0rd"), eq("old-hash"))).thenReturn(true);
		lenient().when(passwordEncoder.matches(eq("NewPassw0rd"), eq("old-hash"))).thenReturn(false);
		lenient().when(passwordEncoder.encode("NewPassw0rd")).thenReturn("new-hash");
	}

	@Test
	void login_success_issuesTokensAndResetsFailures() {
		UserFacade.UserAccount account = account(9L, false);
		when(userFacade.findPasswordCredential("alice")).thenReturn(Optional.of(new UserFacade.CredentialRecord(9L, "h")));
		when(passwordEncoder.matches("Passw0rdX", "h")).thenReturn(true);
		when(userFacade.findById(9L)).thenReturn(Optional.of(account));
		when(tokenService.issue(9L, "ADMIN", "password", "1.1.1.1", "ua", 3L))
			.thenReturn(new TokenPair("at", "rt", 7200));
		when(sessionAuthenticator.permissionsOf(9L)).thenReturn(java.util.Set.of("system:user:list"));

		AuthAppService.AuthResult result = service.login(
				new AuthAppService.LoginCommand("Alice", "Passw0rdX", "admin"), "1.1.1.1", "ua");

		assertThat(result.tokens().accessToken()).isEqualTo("at");
		assertThat(result.user().username()).isEqualTo("alice");
		assertThat(result.user().permissions()).containsExactly("system:user:list");
		verify(attemptLimiter).reset("alice");
		verify(rateLimiter).check("login", "1.1.1.1");
	}

	@Test
	void login_wrongPassword_recordsFailureAndThrowsBadCredentials() {
		when(userFacade.findPasswordCredential("alice"))
			.thenReturn(Optional.of(new UserFacade.CredentialRecord(9L, "h")));
		when(passwordEncoder.matches("wrong", "h")).thenReturn(false);

		assertThatThrownBy(() -> service.login(new AuthAppService.LoginCommand("alice", "wrong", "WEB"), "1.1.1.1", "ua"))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.BAD_CREDENTIALS));
		verify(attemptLimiter).recordFailure("alice");
		verify(attemptLimiter, never()).reset(anyString());
		verify(tokenService, never()).issue(anyLong(), anyString(), anyString(), anyString(), anyString(), anyLong());
	}

	@Test
	void login_unknownUser_usesSameBadCredentialsError() {
		when(userFacade.findPasswordCredential("ghost")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.login(new AuthAppService.LoginCommand("ghost", "whatever1", null), "1.1.1.1", null))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.BAD_CREDENTIALS));
		verify(attemptLimiter).recordFailure("ghost");
	}

	@Test
	void login_locked_throwsAccountLockedBeforeCheckingPassword() {
		org.mockito.Mockito.doThrow(new RateLimitException(ErrorCode.ACCOUNT_LOCKED, 600))
			.when(attemptLimiter)
			.assertNotLocked("alice");

		assertThatThrownBy(() -> service.login(new AuthAppService.LoginCommand("alice", "Passw0rdX", "WEB"), "1.1.1.1", null))
			.isInstanceOf(RateLimitException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.ACCOUNT_LOCKED));
		verifyNoInteractions(userFacade);
	}

	@Test
	void login_disabledAccount_throwsAccountDisabled() {
		when(userFacade.findPasswordCredential("alice")).thenReturn(Optional.of(new UserFacade.CredentialRecord(9L, "h")));
		when(passwordEncoder.matches("Passw0rdX", "h")).thenReturn(true);
		when(userFacade.findById(9L)).thenReturn(Optional.of(account(9L, true)));

		assertThatThrownBy(() -> service.login(new AuthAppService.LoginCommand("alice", "Passw0rdX", "WEB"), "1.1.1.1", null))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.ACCOUNT_DISABLED));
		verify(tokenService, never()).issue(anyLong(), anyString(), anyString(), anyString(), anyString(), anyLong());
	}

	@Test
	void login_providerDisabled_throwsProviderDisabled() {
		AuthProperties.Provider provider = new AuthProperties.Provider();
		provider.setEnabled(false);
		properties.getProvider().put("password", provider);

		assertThatThrownBy(() -> service.login(new AuthAppService.LoginCommand("alice", "Passw0rdX", "WEB"), "1.1.1.1", null))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.PROVIDER_DISABLED));
		verifyNoInteractions(rateLimiter, attemptLimiter, userFacade);
	}

	@Test
	void register_disabled_throwsRegisterDisabled() {
		properties.setRegisterEnabled(false);

		assertThatThrownBy(() -> service.register(new AuthAppService.RegisterCommand("alice_01", "Passw0rdX", null), "1.1.1.1", null))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.REGISTER_DISABLED));
		verifyNoInteractions(userFacade);
	}

	@Test
	void register_weakPassword_throwsWeakPassword() {
		assertThatThrownBy(() -> service.register(new AuthAppService.RegisterCommand("alice_01", "password1", null), "1.1.1.1", null))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.WEAK_PASSWORD));
		verifyNoInteractions(userFacade);
	}

	@Test
	void register_success_createsArgon2CredentialAndIssuesTokens() {
		when(passwordEncoder.encode("Passw0rdX")).thenReturn("argon2-hash");
		when(userFacade.createUser(any())).thenReturn(account(9L, false));
		when(tokenService.issue(eq(9L), eq("WEB"), eq("password"), eq("1.1.1.1"), eq("ua"), eq(3L)))
			.thenReturn(new TokenPair("at", "rt", 7200));
		when(sessionAuthenticator.permissionsOf(9L)).thenReturn(java.util.Set.of());

		service.register(new AuthAppService.RegisterCommand("Alice_01", "Passw0rdX", "Alice"), "1.1.1.1", "ua");

		ArgumentCaptor<UserFacade.CreateUserCommand> captor = ArgumentCaptor.forClass(UserFacade.CreateUserCommand.class);
		verify(userFacade).createUser(captor.capture());
		assertThat(captor.getValue().providerUid()).isEqualTo("alice_01");
		assertThat(captor.getValue().credential()).isEqualTo("argon2-hash");
		assertThat(captor.getValue().nickname()).isEqualTo("Alice");
		assertThat(captor.getValue().verifiedAt()).isEqualTo(LocalDateTime.of(2026, 12, 21, 10, 0));
	}

	@Test
	void changePassword_wrongOldPassword_throwsBadCredentials() {
		SessionAuthenticator.AuthenticatedUser current = new SessionAuthenticator.AuthenticatedUser(9L, "alice", "ADMIN",
				3L, java.util.Set.of(), "at");
		when(passwordEncoder.matches("WrongOld1", "old-hash")).thenReturn(false);

		assertThatThrownBy(() -> service.changePassword(current, "WrongOld1", "NewPassw0rd", "1.1.1.1", null))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.BAD_CREDENTIALS));
		verify(userFacade, never()).updateCredential(anyLong(), anyString(), anyString());
	}

	@Test
	void changePassword_success_updatesCredentialAndRevokesOtherSessions() {
		SessionAuthenticator.AuthenticatedUser current = new SessionAuthenticator.AuthenticatedUser(9L, "alice", "ADMIN",
				3L, java.util.Set.of(), "at");

		service.changePassword(current, "OldPassw0rd", "NewPassw0rd", "1.1.1.1", "ua");

		verify(userFacade).updateCredential(9L, "password", "new-hash");
		verify(tokenService).revokeOtherSessions(9L, "ADMIN", "at");
	}

	private static UserFacade.UserAccount account(Long id, boolean disabled) {
		return new UserFacade.UserAccount(id, "Alice", null, disabled ? "DISABLED" : "NORMAL", disabled, 3L, null,
				LocalDateTime.of(2026, 12, 1, 0, 0));
	}

}