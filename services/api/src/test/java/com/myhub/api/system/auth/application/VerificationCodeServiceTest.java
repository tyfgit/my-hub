package com.myhub.api.system.auth.application;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.system.auth.domain.VerificationChannel;
import com.myhub.api.system.auth.domain.VerificationCodeSender;
import com.myhub.api.system.auth.domain.VerificationCodeStore;
import com.myhub.api.system.auth.domain.VerificationResult;
import com.myhub.api.system.auth.domain.VerificationScene;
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
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VerificationCodeServiceTest {

	@Mock
	private VerificationCodeStore store;

	@Mock
	private VerificationCodeSender sender;

	@Mock
	private UserFacade userFacade;

	private AuthProperties properties;

	private VerificationCodeService service;

	private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T04:00:00Z"), ZoneId.of("Asia/Shanghai"));

	@BeforeEach
	void setUp() {
		properties = new AuthProperties();
		AuthProperties.Provider email = new AuthProperties.Provider();
		email.setEnabled(true);
		properties.getProvider().put("email-code", email);
		service = new VerificationCodeService(properties, store, sender, userFacade, CLOCK);
		lenient().when(store.incrementCounter(anyString(), any(Duration.class))).thenReturn(1L);
	}

	@Test
	void sendRejectsDisabledChannel() {
		AuthProperties disabled = new AuthProperties();
		VerificationCodeService svc = new VerificationCodeService(disabled, store, sender, userFacade, CLOCK);
		assertThatThrownBy(() -> svc.send("email", "a@b.com", "login", null, "1.2.3.4"))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.PROVIDER_DISABLED));
		verifyNoInteractions(store, sender);
	}

	@Test
	void sendRejectsInvalidTarget() {
		assertThatThrownBy(() -> service.send("email", "not-an-email", "login", null, "1.2.3.4"))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.BAD_REQUEST));
		verifyNoInteractions(store, sender);
	}

	@Test
	void sendNormalizesEmailAndStoresGeneratedCode() {
		when(store.tryAcquireCooldown(VerificationChannel.EMAIL, VerificationScene.LOGIN, "user@example.com"))
			.thenReturn(true);
		service.send("email", "  User@Example.COM ", "login", null, "1.2.3.4");

		ArgumentCaptor<String> codeCaptor = ArgumentCaptor.forClass(String.class);
		verify(sender).send(eq(VerificationChannel.EMAIL), eq("user@example.com"), eq(VerificationScene.LOGIN),
				codeCaptor.capture());
		String code = codeCaptor.getValue();
		assertThat(code).matches("\\d{6}");
		verify(store).save(VerificationChannel.EMAIL, VerificationScene.LOGIN, "user@example.com", code);
	}

	@Test
	void sendRejectsWhenCooldownActive() {
		when(store.tryAcquireCooldown(any(), any(), anyString())).thenReturn(false);
		assertThatThrownBy(() -> service.send("email", "user@example.com", "login", null, "1.2.3.4"))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.RATE_LIMITED));
		verifyNoInteractions(sender);
		verify(store, never()).save(any(), any(), anyString(), anyString());
	}

	@Test
	void sendRejectsWhenDailyLimitExceeded() {
		when(store.incrementCounter(anyString(), any(Duration.class))).thenReturn(1L).thenReturn(11L);
		assertThatThrownBy(() -> service.send("email", "user@example.com", "login", null, "1.2.3.4"))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.RATE_LIMITED));
		verifyNoInteractions(sender);
	}

	@Test
	void sendRejectsWhenHourlyIpLimitExceeded() {
		when(store.incrementCounter(anyString(), any(Duration.class))).thenReturn(21L);
		assertThatThrownBy(() -> service.send("email", "user@example.com", "login", null, "1.2.3.4"))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.RATE_LIMITED));
		verifyNoInteractions(sender);
	}

	@Test
	void sendFailureReleasesCooldownAndSkipsSave() {
		when(store.tryAcquireCooldown(any(), any(), anyString())).thenReturn(true);
		doThrow(new IllegalStateException("smtp down")).when(sender).send(any(), any(), any(), any());
		assertThatThrownBy(() -> service.send("email", "user@example.com", "login", null, "1.2.3.4"))
			.isInstanceOf(IllegalStateException.class);
		verify(store).releaseCooldown(VerificationChannel.EMAIL, VerificationScene.LOGIN, "user@example.com");
		verify(store, never()).save(any(), any(), anyString(), anyString());
	}

	@Test
	void bindSceneRequiresAuthenticatedUser() {
		assertThatThrownBy(() -> service.send("email", "user@example.com", "bind", null, "1.2.3.4"))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.UNAUTHENTICATED));
		verifyNoInteractions(sender);
	}

	@Test
	void bindSceneRejectsWhenUserAlreadyHasProvider() {
		when(userFacade.hasProviderIdentity(10L, "email")).thenReturn(true);
		assertThatThrownBy(() -> service.send("email", "user@example.com", "bind", 10L, "1.2.3.4"))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.BAD_REQUEST));
		verifyNoInteractions(sender);
	}

	@Test
	void bindSceneRejectsTargetBoundToOtherAccount() {
		when(userFacade.hasProviderIdentity(10L, "email")).thenReturn(false);
		when(userFacade.findByProvider("email", "user@example.com"))
			.thenReturn(Optional.of(new UserFacade.UserAccount(99L, "other", null, "NORMAL", false, 0L, null, null)));
		assertThatThrownBy(() -> service.send("email", "user@example.com", "bind", 10L, "1.2.3.4"))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.IDENTITY_TAKEN));
		verifyNoInteractions(sender);
	}

	@Test
	void verifyMapsStoreResultToErrors() {
		when(store.verifyAndConsume(eq(VerificationChannel.EMAIL), eq(VerificationScene.LOGIN), eq("user@example.com"),
				eq("123456"), anyInt())).thenReturn(VerificationResult.OK);
		assertThat(service.verify("email", "user@example.com", VerificationScene.LOGIN, "123456"))
			.isEqualTo("user@example.com");

		when(store.verifyAndConsume(any(), any(), anyString(), anyString(), anyInt()))
			.thenReturn(VerificationResult.WRONG);
		assertThatThrownBy(() -> service.verify("email", "user@example.com", VerificationScene.LOGIN, "000000"))
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.VERIFICATION_CODE_WRONG));

		when(store.verifyAndConsume(any(), any(), anyString(), anyString(), anyInt()))
			.thenReturn(VerificationResult.EXPIRED);
		assertThatThrownBy(() -> service.verify("email", "user@example.com", VerificationScene.LOGIN, "000000"))
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.VERIFICATION_CODE_EXPIRED));

		when(store.verifyAndConsume(any(), any(), anyString(), anyString(), anyInt()))
			.thenReturn(VerificationResult.LOCKED);
		assertThatThrownBy(() -> service.verify("email", "user@example.com", VerificationScene.LOGIN, "000000"))
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.VERIFICATION_CODE_EXPIRED));
	}

	@Test
	void verifyRejectsBlankCodeWithoutTouchingStore() {
		assertThatThrownBy(() -> service.verify("email", "user@example.com", VerificationScene.LOGIN, " "))
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.VERIFICATION_CODE_WRONG));
		verifyNoInteractions(store);
	}

}