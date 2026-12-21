package com.myhub.api.system.auth.application;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.system.auth.domain.AccountAttemptLimiter;
import com.myhub.api.system.auth.domain.ClientType;
import com.myhub.api.system.auth.domain.LoginLog;
import com.myhub.api.system.auth.domain.PasswordPolicy;
import com.myhub.api.system.auth.domain.RequestRateLimiter;
import com.myhub.api.system.auth.domain.SessionInfo;
import com.myhub.api.system.auth.domain.SessionStore;
import com.myhub.api.system.user.application.UserFacade;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 认证用例编排（P0：账号密码注册登录、刷新、登出、改密、会话管理、Provider 开关）。
 */
@Service
public class AuthAppService {

	public record ProviderItem(String code, String name, boolean enabled) {
	}

	public record ProviderCatalog(boolean registerEnabled, List<ProviderItem> providers) {
	}

	public record UserView(Long id, String username, String nickname, String avatarUrl, String status,
			Set<String> permissions) {
	}

	public record AuthResult(TokenPair tokens, UserView user) {
	}

	public record SessionView(String clientType, String loginType, String ip, String ua, long loginAtEpochMs,
			boolean current) {
	}

	public record RegisterCommand(String username, String password, String nickname) {
	}

	public record LoginCommand(String username, String password, String clientType) {
	}

	private static final String PROVIDER_PASSWORD = "password";

	private static final List<String[]> PROVIDER_CATALOG = List.of(new String[] { "password", "账号密码" },
			new String[] { "email-code", "邮箱验证码" }, new String[] { "sms-code", "手机验证码" },
			new String[] { "wechat", "微信登录" }, new String[] { "qq", "QQ 登录" });

	private final AuthProperties properties;

	private final UserFacade userFacade;

	private final PasswordEncoder passwordEncoder;

	private final TokenService tokenService;

	private final SessionAuthenticator sessionAuthenticator;

	private final SessionStore sessionStore;

	private final AccountAttemptLimiter attemptLimiter;

	private final RequestRateLimiter rateLimiter;

	private final LoginLogService loginLogService;

	private final Clock clock;

	public AuthAppService(AuthProperties properties, UserFacade userFacade, PasswordEncoder passwordEncoder,
			TokenService tokenService, SessionAuthenticator sessionAuthenticator, SessionStore sessionStore,
			AccountAttemptLimiter attemptLimiter, RequestRateLimiter rateLimiter, LoginLogService loginLogService,
			Clock clock) {
		this.properties = properties;
		this.userFacade = userFacade;
		this.passwordEncoder = passwordEncoder;
		this.tokenService = tokenService;
		this.sessionAuthenticator = sessionAuthenticator;
		this.sessionStore = sessionStore;
		this.attemptLimiter = attemptLimiter;
		this.rateLimiter = rateLimiter;
		this.loginLogService = loginLogService;
		this.clock = clock;
	}

	/**
	 * 已启用的登录方式清单（三端登录页据此动态渲染入口）。
	 */
	public ProviderCatalog providers() {
		List<ProviderItem> items = PROVIDER_CATALOG.stream()
			.map(p -> new ProviderItem(p[0], p[1], properties.isProviderEnabled(p[0])))
			.toList();
		return new ProviderCatalog(properties.isRegisterEnabled(), items);
	}

	/**
	 * 账号密码注册：校验用户名/密码强度 → Argon2id 哈希 → 建号 → 直接签发会话。
	 */
	public AuthResult register(RegisterCommand command, String ip, String ua) {
		if (!properties.isRegisterEnabled()) {
			throw new BusinessException(ErrorCode.REGISTER_DISABLED);
		}
		rateLimiter.check("register", ip);
		String username = PasswordPolicy.validateUsername(command.username());
		PasswordPolicy.validate(command.password());
		String nickname = normalizeNickname(command.nickname(), username);

		UserFacade.UserAccount user;
		try {
			user = userFacade.createUser(new UserFacade.CreateUserCommand(nickname, PROVIDER_PASSWORD, username,
					passwordEncoder.encode(command.password()), LocalDateTime.now(clock)));
		}
		catch (BusinessException ex) {
			loginLogService.record(null, username, LoginLog.ACTION_REGISTER, PROVIDER_PASSWORD, ClientType.WEB.name(),
					ip, ua, LoginLog.RESULT_FAILURE, ex.errorCode().code(), "注册失败");
			throw ex;
		}
		TokenPair tokens = tokenService.issue(user.id(), ClientType.WEB.name(), PROVIDER_PASSWORD, ip, ua,
				user.permVersion());
		userFacade.recordLoginSuccess(user.id(), LocalDateTime.now(clock));
		loginLogService.record(user.id(), username, LoginLog.ACTION_REGISTER, PROVIDER_PASSWORD, ClientType.WEB.name(),
				ip, ua, LoginLog.RESULT_SUCCESS, null, null);
		return new AuthResult(tokens, toUserView(user, username));
	}

	/**
	 * 密码登录：IP 限流 → 账号锁定检查 → Argon2id 校验 → 签发令牌。
	 */
	public AuthResult login(LoginCommand command, String ip, String ua) {
		if (!properties.isProviderEnabled(PROVIDER_PASSWORD)) {
			throw new BusinessException(ErrorCode.PROVIDER_DISABLED);
		}
		rateLimiter.check("login", ip);
		String username = PasswordPolicy.normalizeUsername(command.username());
		ClientType clientType = parseClientType(command.clientType());
		attemptLimiter.assertNotLocked(username);

		Optional<UserFacade.CredentialRecord> credential = userFacade.findPasswordCredential(username);
		if (credential.isEmpty() || !passwordEncoder.matches(command.password(), credential.get().credentialHash())) {
			attemptLimiter.recordFailure(username);
			loginLogService.record(credential.map(UserFacade.CredentialRecord::userId).orElse(null), username,
					LoginLog.ACTION_LOGIN, PROVIDER_PASSWORD, clientType.name(), ip, ua, LoginLog.RESULT_FAILURE,
					ErrorCode.BAD_CREDENTIALS.code(), "用户名或密码错误");
			throw new BusinessException(ErrorCode.BAD_CREDENTIALS);
		}
		UserFacade.UserAccount user = userFacade.findById(credential.get().userId())
			.orElseThrow(() -> new BusinessException(ErrorCode.BAD_CREDENTIALS));
		if (user.disabled()) {
			loginLogService.record(user.id(), username, LoginLog.ACTION_LOGIN, PROVIDER_PASSWORD, clientType.name(), ip,
					ua, LoginLog.RESULT_FAILURE, ErrorCode.ACCOUNT_DISABLED.code(), "账号已禁用");
			throw new BusinessException(ErrorCode.ACCOUNT_DISABLED);
		}
		attemptLimiter.reset(username);
		TokenPair tokens = tokenService.issue(user.id(), clientType.name(), PROVIDER_PASSWORD, ip, ua,
				user.permVersion());
		userFacade.recordLoginSuccess(user.id(), LocalDateTime.now(clock));
		loginLogService.record(user.id(), username, LoginLog.ACTION_LOGIN, PROVIDER_PASSWORD, clientType.name(), ip, ua,
				LoginLog.RESULT_SUCCESS, null, null);
		return new AuthResult(tokens, toUserView(user, username));
	}

	/**
	 * 刷新令牌轮换（一次性；重放吊销整族）。
	 */
	public AuthResult refresh(String rawRefreshToken, String ip, String ua) {
		TokenService.RefreshResult result;
		try {
			result = tokenService.refresh(rawRefreshToken, ip, ua);
		}
		catch (BusinessException ex) {
			loginLogService.record(null, null, LoginLog.ACTION_REFRESH, null, null, ip, ua,
					LoginLog.RESULT_FAILURE, ex.errorCode().code(), "刷新令牌无效");
			throw ex;
		}
		UserFacade.UserAccount user = userFacade.findById(result.userId())
			.orElseThrow(() -> new BusinessException(ErrorCode.REFRESH_TOKEN_INVALID));
		loginLogService.record(user.id(), sessionAuthenticator.usernameOf(user.id()), LoginLog.ACTION_REFRESH, null,
				result.clientType(), ip, ua, LoginLog.RESULT_SUCCESS, null, null);
		return new AuthResult(result.tokens(), toUserView(user, sessionAuthenticator.usernameOf(user.id())));
	}

	/**
	 * 注销当前会话：删 Redis 会话 + 吊销当前端刷新令牌。
	 */
	public void logout(SessionAuthenticator.AuthenticatedUser current, String ip, String ua) {
		tokenService.logout(current.userId(), current.clientType(), current.accessToken());
		loginLogService.record(current.userId(), current.username(), LoginLog.ACTION_LOGOUT, null, current.clientType(),
				ip, ua, LoginLog.RESULT_SUCCESS, null, null);
	}

	/**
	 * 当前用户信息 + 权限码集合。
	 */
	public UserView me(Long userId) {
		UserFacade.UserAccount user = userFacade.findById(userId)
			.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
		String username = sessionAuthenticator.usernameOf(userId);
		if (username == null || username.isBlank()) {
			username = user.nickname();
		}
		return toUserView(user, username);
	}

	/**
	 * 当前用户绑定方式列表（已脱敏）。
	 */
	public List<UserFacade.IdentityView> identities(Long userId) {
		return userFacade.listIdentities(userId);
	}

	/**
	 * 修改密码：验旧 → 强度校验 → 更新 Argon2id → 吊销其他端会话与刷新令牌。
	 */
	public void changePassword(SessionAuthenticator.AuthenticatedUser current, String oldPassword, String newPassword,
			String ip, String ua) {
		String currentHash = userFacade.findPasswordHash(current.userId())
			.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "未绑定账号密码登录方式"));
		if (!passwordEncoder.matches(oldPassword, currentHash)) {
			throw new BusinessException(ErrorCode.BAD_CREDENTIALS, "原密码错误");
		}
		PasswordPolicy.validate(newPassword);
		if (passwordEncoder.matches(newPassword, currentHash)) {
			throw new BusinessException(ErrorCode.WEAK_PASSWORD, "新密码不能与旧密码相同");
		}
		userFacade.updateCredential(current.userId(), PROVIDER_PASSWORD, passwordEncoder.encode(newPassword));
		tokenService.revokeOtherSessions(current.userId(), current.clientType(), current.accessToken());
		loginLogService.record(current.userId(), current.username(), LoginLog.ACTION_CHANGE_PASSWORD, PROVIDER_PASSWORD,
				current.clientType(), ip, ua, LoginLog.RESULT_SUCCESS, null, null);
	}

	/**
	 * 列出当前用户各端会话（不含 token）。
	 */
	public List<SessionView> listSessions(Long userId, String currentAccessToken) {
		return sessionStore.listUserSessions(userId)
			.stream()
			.map(s -> toSessionView(s, currentAccessToken))
			.sorted(Comparator.comparing(SessionView::current).reversed())
			.toList();
	}

	/**
	 * 下线指定端的会话（我的会话管理）。
	 */
	public void removeSession(Long userId, String clientType, String ip, String ua) {
		ClientType type = parseClientType(clientType);
		tokenService.kickClient(userId, type.name());
		loginLogService.record(userId, null, LoginLog.ACTION_LOGOUT, null, type.name(), ip, ua,
				LoginLog.RESULT_SUCCESS, null, "主动下线该端会话");
	}

	private static SessionView toSessionView(SessionInfo s, String currentAccessToken) {
		return new SessionView(s.clientType(), s.loginType(), s.ip(), s.ua(), s.loginAtEpochMs(),
				currentAccessToken != null && currentAccessToken.equals(s.accessToken()));
	}

	private UserView toUserView(UserFacade.UserAccount user, String username) {
		Set<String> permissions = sessionAuthenticator.permissionsOf(user.id());
		return new UserView(user.id(), username, user.nickname(), user.avatarUrl(), user.status(), permissions);
	}

	/**
	 * 扩展渠道（验证码 / OAuth）登录成功后的统一收口：签发令牌、记录最近登录、写登录日志。
	 */
	public AuthResult completeLogin(UserFacade.UserAccount user, String loginType, ClientType clientType, String ip,
			String ua, String detail) {
		String username = sessionAuthenticator.usernameOf(user.id());
		if (username == null || username.isBlank()) {
			username = user.nickname();
		}
		TokenPair tokens = tokenService.issue(user.id(), clientType.name(), loginType, ip, ua, user.permVersion());
		userFacade.recordLoginSuccess(user.id(), LocalDateTime.now(clock));
		loginLogService.record(user.id(), username, LoginLog.ACTION_LOGIN, loginType, clientType.name(), ip, ua,
				LoginLog.RESULT_SUCCESS, null, detail);
		return new AuthResult(tokens, toUserView(user, username));
	}

	/** 取用户系统用户名（脱敏日志用）。 */
	public String usernameOf(Long userId) {
		return sessionAuthenticator.usernameOf(userId);
	}

	private static String normalizeNickname(String raw, String fallback) {
		String nickname = raw == null || raw.isBlank() ? fallback : raw.trim();
		if (nickname.length() > 32) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "昵称不能超过 32 个字符");
		}
		return nickname;
	}

	public static ClientType parseClientType(String raw) {
		if (raw == null || raw.isBlank()) {
			return ClientType.WEB;
		}
		try {
			return ClientType.fromCode(raw);
		}
		catch (IllegalArgumentException ex) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "clientType 取值不合法");
		}
	}

}