package com.myhub.api.system.auth.application;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.system.auth.domain.ClientType;
import com.myhub.api.system.auth.domain.VerificationChannel;
import com.myhub.api.system.auth.domain.VerificationScene;
import com.myhub.api.system.user.application.UserFacade;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CodeLoginServiceTest {

	@Mock
	private VerificationCodeService verificationCodeService;

	@Mock
	private AuthAppService authAppService;

	@Mock
	private UserFacade userFacade;

	@Mock
	private LoginLogService loginLogService;

	private AuthProperties properties;

	private CodeLoginService service;

	private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T04:00:00Z"), ZoneId.of("Asia/Shanghai"));

	private static final UserFacade.UserAccount USER = new UserFacade.UserAccount(10L, "小明", null, "NORMAL", false,
			1L, null, null);

	@BeforeEach
	void setUp() {
		properties = new AuthProperties();
		service = new CodeLoginService(verificationCodeService, authAppService, properties, userFacade, loginLogService,
				CLOCK);
		lenient().when(verificationCodeService.parseChannel("email")).thenReturn(VerificationChannel.EMAIL);
		lenient().when(verificationCodeService.verify(eq("email"), eq("user@example.com"),
				eq(VerificationScene.LOGIN), eq("123456"))).thenReturn("user@example.com");
	}

	@Test
	void loginExistingUserCompletesLogin() {
		when(userFacade.findByProvider("email", "user@example.com")).thenReturn(Optional.of(USER));
		AuthAppService.AuthResult expected = mock(AuthAppService.AuthResult.class);
		when(authAppService.completeLogin(eq(USER), eq("email-code"), eq(ClientType.WEB), anyString(), anyString(),
				any())).thenReturn(expected);

		AuthAppService.AuthResult result = service.login("email", "user@example.com", "123456", null, "1.2.3.4", "ua");

		assertThat(result).isSameAs(expected);
		verify(verificationCodeService).requireEnabled(VerificationChannel.EMAIL);
		verify(userFacade, never()).createUser(any());
	}

	@Test
	void loginFirstTimeCreatesUserWithMaskedNickname() {
		when(userFacade.findByProvider("email", "user@example.com")).thenReturn(Optional.empty());
		when(userFacade.createUser(any())).thenReturn(USER);
		AuthAppService.AuthResult expected = mock(AuthAppService.AuthResult.class);
		when(authAppService.completeLogin(eq(USER), eq("email-code"), eq(ClientType.WEB), anyString(), anyString(),
				any())).thenReturn(expected);

		AuthAppService.AuthResult result = service.login("email", "user@example.com", "123456", "WEB", "1.2.3.4", "ua");

		assertThat(result).isSameAs(expected);
		ArgumentCaptor<UserFacade.CreateUserCommand> captor = ArgumentCaptor.forClass(UserFacade.CreateUserCommand.class);
		verify(userFacade).createUser(captor.capture());
		assertThat(captor.getValue().nickname()).isEqualTo("user");
		assertThat(captor.getValue().provider()).isEqualTo("email");
		assertThat(captor.getValue().providerUid()).isEqualTo("user@example.com");
		assertThat(captor.getValue().credential()).isNull();
	}

	@Test
	void loginRejectsUnknownAccountWhenAutoCreateDisabled() {
		properties.getOauth().setAutoCreate(false);
		when(userFacade.findByProvider("email", "user@example.com")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.login("email", "user@example.com", "123456", "WEB", "1.2.3.4", "ua"))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.NOT_FOUND));
		verify(userFacade, never()).createUser(any());
	}

	@Test
	void loginRejectsDisabledAccount() {
		UserFacade.UserAccount disabled = new UserFacade.UserAccount(11L, "禁用", null, "DISABLED", true, 1L, null,
				null);
		when(userFacade.findByProvider("email", "user@example.com")).thenReturn(Optional.of(disabled));

		assertThatThrownBy(() -> service.login("email", "user@example.com", "123456", "WEB", "1.2.3.4", "ua"))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.ACCOUNT_DISABLED));
		verify(authAppService, never()).completeLogin(any(), any(), any(), any(), any(), any());
	}

}