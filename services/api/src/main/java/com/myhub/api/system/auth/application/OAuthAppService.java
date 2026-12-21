package com.myhub.api.system.auth.application;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.common.SecureTokens;
import com.myhub.api.system.auth.domain.ClientType;
import com.myhub.api.system.auth.domain.LoginLog;
import com.myhub.api.system.auth.domain.OAuthClient;
import com.myhub.api.system.auth.domain.OAuthState;
import com.myhub.api.system.auth.domain.OAuthStateStore;
import com.myhub.api.system.auth.domain.OAuthUserInfo;
import com.myhub.api.system.user.application.UserFacade;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 第三方 OAuth2 登录（微信 / QQ）：授权地址生成（state 存 Redis 5 分钟）→ 回调 code 换资料 → 登录或自动建号。
 */
@Service
public class OAuthAppService {

	public static final Duration STATE_TTL = Duration.ofMinutes(5);

	private final AuthProperties properties;

	private final OAuthStateStore stateStore;

	private final Map<String, OAuthClient> clients;

	private final UserFacade userFacade;

	private final AuthAppService authAppService;

	private final LoginLogService loginLogService;

	private final Clock clock;

	public OAuthAppService(AuthProperties properties, OAuthStateStore stateStore, List<OAuthClient> clientList,
			UserFacade userFacade, AuthAppService authAppService, LoginLogService loginLogService, Clock clock) {
		this.properties = properties;
		this.stateStore = stateStore;
		this.clients = clientList.stream().collect(Collectors.toMap(OAuthClient::provider, Function.identity()));
		this.userFacade = userFacade;
		this.authAppService = authAppService;
		this.loginLogService = loginLogService;
		this.clock = clock;
	}

	/** 授权地址与一次性 state。 */
	public record AuthorizeResult(String provider, String url, String state) {
	}

	/**
	 * 生成授权地址并记录一次性 state。默认只处理登录场景；bind 时记录当前用户。
	 */
	public AuthorizeResult authorizeUrl(String providerRaw, String clientTypeRaw, String redirectUriOverride,
			Long bindUserId) {
		String provider = normalizeProvider(providerRaw);
		OAuthClient client = requireEnabledClient(provider);
		ClientType clientType = AuthAppService.parseClientType(clientTypeRaw);
		String state = SecureTokens.randomToken();
		stateStore.save(state,
				new OAuthState(provider, clientType.name(), redirectUriOverride, bindUserId == null
						? OAuthState.SCENE_LOGIN : OAuthState.SCENE_BIND, bindUserId), STATE_TTL);
		return new AuthorizeResult(provider, client.authorizeUrl(state, redirectUriOverride), state);
	}

	/**
	 * OAuth 回调登录：一次性 state 校验 → code 换资料 → 命中身份登录；未命中且 auto-create 则建号。
	 */
	public AuthAppService.AuthResult login(String providerRaw, String code, String stateRaw, String clientTypeRaw,
			String ip, String ua) {
		String provider = normalizeProvider(providerRaw);
		OAuthClient client = requireEnabledClient(provider);
		OAuthState state = requireState(stateRaw, provider, OAuthState.SCENE_LOGIN);
		ClientType clientType = (clientTypeRaw == null || clientTypeRaw.isBlank())
				? AuthAppService.parseClientType(state.clientType()) : AuthAppService.parseClientType(clientTypeRaw);
		OAuthUserInfo info = client.exchange(code, state.redirectUri());
		String uid = info.providerUid();
		Optional<UserFacade.UserAccount> existing = userFacade.findByProvider(provider, uid);
		UserFacade.UserAccount user;
		String detail = null;
		if (existing.isPresent()) {
			user = existing.get();
		}
		else {
			if (!properties.getOauth().isAutoCreate()) {
				loginLogService.record(null, info.nickname(), LoginLog.ACTION_LOGIN, provider, clientType.name(), ip, ua,
						LoginLog.RESULT_FAILURE, ErrorCode.NOT_FOUND.code(), "OAuth 首次登录未找到关联账号");
				throw new BusinessException(ErrorCode.NOT_FOUND, "该第三方账号尚未绑定，请先使用其他方式登录后绑定");
			}
			String nickname = info.nickname() == null || info.nickname().isBlank() ? "用户" : info.nickname();
			if (nickname.length() > 32) {
				nickname = nickname.substring(0, 32);
			}
			user = userFacade.createUser(new UserFacade.CreateUserCommand(nickname, provider, uid, null,
					LocalDateTime.now(clock)));
			detail = "OAuth 首次登录自动建号";
		}
		if (user.disabled()) {
			loginLogService.record(user.id(), user.nickname(), LoginLog.ACTION_LOGIN, provider, clientType.name(), ip, ua,
					LoginLog.RESULT_FAILURE, ErrorCode.ACCOUNT_DISABLED.code(), "账号已禁用");
			throw new BusinessException(ErrorCode.ACCOUNT_DISABLED);
		}
		return authAppService.completeLogin(user, provider, clientType, ip, ua, detail);
	}

	/**
	 * 已登录用户通过 OAuth 绑定第三方账号：state 必须由同一用户发起。
	 */
	public UserFacade.IdentityView bind(Long currentUserId, String providerRaw, String code, String stateRaw, String ip,
			String ua) {
		String provider = normalizeProvider(providerRaw);
		OAuthClient client = requireEnabledClient(provider);
		OAuthState state = requireState(stateRaw, provider, OAuthState.SCENE_BIND);
		if (state.bindUserId() == null || !state.bindUserId().equals(currentUserId)) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "授权请求与当前用户不匹配");
		}
		OAuthUserInfo info = client.exchange(code, state.redirectUri());
		userFacade.addIdentity(currentUserId, provider, info.providerUid(), null, LocalDateTime.now(clock));
		loginLogService.record(currentUserId, authAppService.usernameOf(currentUserId), LoginLog.ACTION_BIND, provider,
				state.clientType(), ip, ua, LoginLog.RESULT_SUCCESS, null, null);
		return userFacade.listIdentities(currentUserId)
			.stream()
			.filter(i -> provider.equals(i.provider()))
			.findFirst()
			.orElseThrow(() -> new BusinessException(ErrorCode.IDENTITY_NOT_FOUND));
	}

	private OAuthState requireState(String stateRaw, String provider, String scene) {
		if (stateRaw == null || stateRaw.isBlank()) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少授权 state");
		}
		OAuthState state = stateStore.consume(stateRaw.trim())
			.orElseThrow(() -> new BusinessException(ErrorCode.BAD_REQUEST, "授权已过期或已使用，请重新发起"));
		if (!provider.equals(state.provider()) || !scene.equals(state.scene())) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "授权请求不匹配");
		}
		return state;
	}

	private String normalizeProvider(String raw) {
		String value = raw == null ? "" : raw.trim().toLowerCase(java.util.Locale.ROOT);
		if (!clients.containsKey(value)) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "provider 仅支持 wechat / qq");
		}
		return value;
	}

	private OAuthClient requireEnabledClient(String provider) {
		if (!properties.isProviderEnabled(provider)) {
			throw new BusinessException(ErrorCode.PROVIDER_DISABLED,
					"wechat".equals(provider) ? "微信登录未启用" : "QQ 登录未启用");
		}
		OAuthClient client = clients.get(provider);
		if (client == null) {
			throw new BusinessException(ErrorCode.PROVIDER_DISABLED);
		}
		return client;
	}

}