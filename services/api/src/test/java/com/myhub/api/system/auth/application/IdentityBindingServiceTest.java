package com.myhub.api.system.auth.application;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.system.auth.domain.VerificationChannel;
import com.myhub.api.system.auth.domain.VerificationScene;
import com.myhub.api.system.user.application.UserFacade;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IdentityBindingServiceTest {

	@Mock
	private VerificationCodeService verificationCodeService;

	@Mock
	private AuthAppService authAppService;

	@Mock
	private UserFacade userFacade;

	@Mock
	private LoginLogService loginLogService;

	private IdentityBindingService service;

	private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T04:00:00Z"), ZoneId.of("Asia/Shanghai"));

	@BeforeEach
	void setUp() {
		service = new IdentityBindingService(verificationCodeService, authAppService, userFacade, loginLogService,
				CLOCK);
		lenient().when(verificationCodeService.parseChannel("email")).thenReturn(VerificationChannel.EMAIL);
		lenient().when(authAppService.usernameOf(10L)).thenReturn("uitest");
	}

	@Test
	void bindEmailVerifiesCodeThenAddsIdentity() {
		when(userFacade.hasProviderIdentity(10L, "email")).thenReturn(false);
		when(verificationCodeService.verify("email", "user@example.com", VerificationScene.BIND, "123456"))
			.thenReturn("user@example.com");
		UserFacade.IdentityView view = new UserFacade.IdentityView(5L, "email", "u***@example.com", null, null);
		when(userFacade.listIdentities(10L)).thenReturn(List.of(view));

		UserFacade.IdentityView result = service.bind(10L, "email", "user@example.com", "123456", "1.2.3.4", "ua");

		assertThat(result).isSameAs(view);
		verify(userFacade).addIdentity(eq(10L), eq("email"), eq("user@example.com"), eq(null), any());
		verify(loginLogService).record(eq(10L), any(), eq("BIND"), eq("email-code"), any(), anyString(), anyString(),
				eq("SUCCESS"), any(), any());
	}

	@Test
	void bindRejectsWhenProviderAlreadyBound() {
		when(userFacade.hasProviderIdentity(10L, "email")).thenReturn(true);
		assertThatThrownBy(() -> service.bind(10L, "email", "user@example.com", "123456", "1.2.3.4", "ua"))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.BAD_REQUEST));
		verify(verificationCodeService, never()).verify(anyString(), anyString(), any(), anyString());
	}

	@Test
	void unbindEmailRequiresVerificationCode() {
		when(userFacade.findIdentityForUser(10L, 5L)).thenReturn(Optional.of(
				new UserFacade.IdentitySecret(5L, "email", "user@example.com")));

		service.unbind(10L, 5L, "email", "123456", "1.2.3.4", "ua");

		verify(verificationCodeService).verify("email", "user@example.com", VerificationScene.UNBIND, "123456");
		verify(userFacade).removeIdentity(10L, 5L);
		verify(loginLogService).record(eq(10L), any(), eq("UNBIND"), eq("email"), any(), anyString(), anyString(),
				eq("SUCCESS"), any(), any());
	}

	@Test
	void unbindOAuthSkipsVerificationCode() {
		when(userFacade.findIdentityForUser(10L, 6L)).thenReturn(Optional.of(
				new UserFacade.IdentitySecret(6L, "wechat", "union-1")));

		service.unbind(10L, 6L, null, null, "1.2.3.4", "ua");

		verify(verificationCodeService, never()).verify(anyString(), anyString(), any(), anyString());
		verify(userFacade).removeIdentity(10L, 6L);
	}

	@Test
	void unbindRejectsMismatchedChannelParameter() {
		when(userFacade.findIdentityForUser(10L, 5L)).thenReturn(Optional.of(
				new UserFacade.IdentitySecret(5L, "email", "user@example.com")));
		when(verificationCodeService.parseChannel("sms")).thenReturn(VerificationChannel.SMS);

		assertThatThrownBy(() -> service.unbind(10L, 5L, "sms", "123456", "1.2.3.4", "ua"))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.BAD_REQUEST));
		verify(userFacade, never()).removeIdentity(any(), any());
	}

	@Test
	void unbindUnknownIdentityThrowsNotFound() {
		when(userFacade.findIdentityForUser(10L, 404L)).thenReturn(Optional.empty());
		assertThatThrownBy(() -> service.unbind(10L, 404L, null, null, "1.2.3.4", "ua"))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.IDENTITY_NOT_FOUND));
	}

}