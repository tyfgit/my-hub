package com.myhub.api.system.auth.application;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.system.auth.domain.ClientType;
import com.myhub.api.system.auth.domain.OAuthClient;
import com.myhub.api.system.auth.domain.OAuthState;
import com.myhub.api.system.auth.domain.OAuthStateStore;
import com.myhub.api.system.auth.domain.OAuthUserInfo;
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
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OAuthAppServiceTest {

	@Mock
	private OAuthStateStore stateStore;

	@Mock
	private OAuthClient wechatClient;

	@Mock
	private UserFacade userFacade;

	@Mock
	private AuthAppService authAppService;

	@Mock
	private LoginLogService loginLogService;

	private AuthProperties properties;

	private OAuthAppService service;

	private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T04:00:00Z"), ZoneId.of("Asia/Shanghai"));

	private static final UserFacade.UserAccount USER = new UserFacade.UserAccount(10L, "小明", null, "NORMAL", false,
			1L, null, null);

	@BeforeEach
	void setUp() {
		properties = new AuthProperties();
		AuthProperties.Provider wechat = new AuthProperties.Provider();
		wechat.setEnabled(true);
		properties.getProvider().put("wechat", wechat);
		lenient().when(wechatClient.provider()).thenReturn("wechat");
		service = new OAuthAppService(properties, stateStore, List.of(wechatClient), userFacade, authAppService,
				loginLogService, CLOCK);
	}

	@Test
	void authorizeUrlStoresOneTimeState() {
		when(wechatClient.authorizeUrl(anyString(), any())).thenAnswer(inv -> "https://open.weixin.qq.com/x?state="
				+ inv.getArgument(0));
		OAuthAppService.AuthorizeResult result = service.authorizeUrl("WeChat", "ADMIN", null, null);

		assertThat(result.provider()).isEqualTo("wechat");
		assertThat(result.state()).isNotBlank();
		assertThat(result.url()).contains(result.state());
		ArgumentCaptor<OAuthState> captor = ArgumentCaptor.forClass(OAuthState.class);
		verify(stateStore).save(eq(result.state()), captor.capture(), eq(OAuthAppService.STATE_TTL));
		assertThat(captor.getValue().scene()).isEqualTo(OAuthState.SCENE_LOGIN);
		assertThat(captor.getValue().clientType()).isEqualTo("ADMIN");
		assertThat(captor.getValue().bindUserId()).isNull();
	}

	@Test
	void authorizeUrlRejectsDisabledProvider() {
		properties.getProvider().get("wechat").setEnabled(false);
		assertThatThrownBy(() -> service.authorizeUrl("wechat", "WEB", null, null))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.PROVIDER_DISABLED));
		verifyNoInteractions(stateStore);
		verify(wechatClient, never()).authorizeUrl(anyString(), any());
	}

	@Test
	void loginExistingIdentityCompletesLogin() {
		when(stateStore.consume("st")).thenReturn(Optional.of(new OAuthState("wechat", "WEB", null,
				OAuthState.SCENE_LOGIN, null)));
		when(wechatClient.exchange("code", null)).thenReturn(new OAuthUserInfo("wechat", "union-1", "union-1", "小明", null));
		when(userFacade.findByProvider("wechat", "union-1")).thenReturn(Optional.of(USER));
		AuthAppService.AuthResult expected = mock(AuthAppService.AuthResult.class);
		when(authAppService.completeLogin(eq(USER), eq("wechat"), eq(ClientType.WEB), anyString(), anyString(), any()))
			.thenReturn(expected);

		AuthAppService.AuthResult result = service.login("wechat", "code", "st", null, "1.2.3.4", "ua");

		assertThat(result).isSameAs(expected);
		verify(userFacade, never()).createUser(any());
	}

	@Test
	void loginFirstTimeAutoCreatesUserWhenAllowed() {
		when(stateStore.consume("st")).thenReturn(Optional.of(new OAuthState("wechat", "WEB", null,
				OAuthState.SCENE_LOGIN, null)));
		when(wechatClient.exchange("code", null)).thenReturn(new OAuthUserInfo("wechat", "union-2", "union-2", "新用户", null));
		when(userFacade.findByProvider("wechat", "union-2")).thenReturn(Optional.empty());
		when(userFacade.createUser(any())).thenReturn(USER);
		AuthAppService.AuthResult expected = mock(AuthAppService.AuthResult.class);
		when(authAppService.completeLogin(eq(USER), eq("wechat"), eq(ClientType.WEB), anyString(), anyString(), any()))
			.thenReturn(expected);

		AuthAppService.AuthResult result = service.login("wechat", "code", "st", null, "1.2.3.4", "ua");

		assertThat(result).isSameAs(expected);
		ArgumentCaptor<UserFacade.CreateUserCommand> captor = ArgumentCaptor.forClass(UserFacade.CreateUserCommand.class);
		verify(userFacade).createUser(captor.capture());
		assertThat(captor.getValue().provider()).isEqualTo("wechat");
		assertThat(captor.getValue().providerUid()).isEqualTo("union-2");
		assertThat(captor.getValue().credential()).isNull();
	}

	@Test
	void loginFirstTimeRejectedWhenAutoCreateDisabled() {
		properties.getOauth().setAutoCreate(false);
		when(stateStore.consume("st")).thenReturn(Optional.of(new OAuthState("wechat", "WEB", null,
				OAuthState.SCENE_LOGIN, null)));
		when(wechatClient.exchange("code", null)).thenReturn(new OAuthUserInfo("wechat", "union-3", null, "新用户", null));
		when(userFacade.findByProvider("wechat", "union-3")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.login("wechat", "code", "st", null, "1.2.3.4", "ua"))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.NOT_FOUND));
		verify(userFacade, never()).createUser(any());
		verify(loginLogService).record(any(), any(), eq("LOGIN"), eq("wechat"), eq("WEB"), anyString(), anyString(),
				eq("FAILURE"), eq("B0404"), any());
	}

	@Test
	void loginRejectsExpiredState() {
		when(stateStore.consume("st")).thenReturn(Optional.empty());
		assertThatThrownBy(() -> service.login("wechat", "code", "st", null, "1.2.3.4", "ua"))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.BAD_REQUEST));
		verify(wechatClient, never()).exchange(anyString(), any());
	}

	@Test
	void loginRejectsDisabledAccount() {
		UserFacade.UserAccount disabled = new UserFacade.UserAccount(11L, "禁用用户", null, "DISABLED", true, 1L, null,
				null);
		when(stateStore.consume("st")).thenReturn(Optional.of(new OAuthState("wechat", "WEB", null,
				OAuthState.SCENE_LOGIN, null)));
		when(wechatClient.exchange("code", null)).thenReturn(new OAuthUserInfo("wechat", "union-4", null, "禁用用户", null));
		when(userFacade.findByProvider("wechat", "union-4")).thenReturn(Optional.of(disabled));

		assertThatThrownBy(() -> service.login("wechat", "code", "st", null, "1.2.3.4", "ua"))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.ACCOUNT_DISABLED));
		verify(authAppService, never()).completeLogin(any(), any(), any(), any(), any(), any());
	}

	@Test
	void bindRejectsStateOwnedByAnotherUser() {
		when(stateStore.consume("st")).thenReturn(Optional.of(new OAuthState("wechat", "WEB", null,
				OAuthState.SCENE_BIND, 99L)));
		assertThatThrownBy(() -> service.bind(10L, "wechat", "code", "st", "1.2.3.4", "ua"))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.BAD_REQUEST));
		verify(wechatClient, never()).exchange(anyString(), any());
	}

	@Test
	void bindAddsIdentityAndReturnsView() {
		when(stateStore.consume("st")).thenReturn(Optional.of(new OAuthState("wechat", "WEB", null,
				OAuthState.SCENE_BIND, 10L)));
		when(wechatClient.exchange("code", null)).thenReturn(new OAuthUserInfo("wechat", "union-5", null, "小明", null));
		UserFacade.IdentityView view = new UserFacade.IdentityView(5L, "wechat", "wx***", null, null);
		when(userFacade.listIdentities(10L)).thenReturn(List.of(view));

		UserFacade.IdentityView result = service.bind(10L, "wechat", "code", "st", "1.2.3.4", "ua");

		assertThat(result).isSameAs(view);
		verify(userFacade).addIdentity(eq(10L), eq("wechat"), eq("union-5"), any(), any());
		verify(loginLogService).record(eq(10L), any(), eq("BIND"), eq("wechat"), eq("WEB"), anyString(), anyString(),
				eq("SUCCESS"), any(), any());
	}

}