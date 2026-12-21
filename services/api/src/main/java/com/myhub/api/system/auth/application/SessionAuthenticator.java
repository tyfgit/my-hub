package com.myhub.api.system.auth.application;

import com.myhub.api.system.auth.domain.PermissionCacheEntry;
import com.myhub.api.system.auth.domain.PermissionCacheStore;
import com.myhub.api.system.auth.domain.SessionInfo;
import com.myhub.api.system.auth.domain.SessionStore;
import com.myhub.api.system.permission.application.PermissionFacade;
import com.myhub.api.system.role.application.RoleFacade;
import com.myhub.api.system.user.application.UserFacade;

import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 会话认证：按 access token 读取 Redis 会话 → 校验用户状态 → 计算权限码（权限缓存 + 版本失效）。
 * <p>
 * 权限缓存键 {@code hub:perm:user:{userId}} 带 perm_version：权限/角色/用户角色变更时递增版本号，
 * 会话校验发现版本落后即重新装载权限，做到变更后下一次请求即时生效。
 */
@Service
public class SessionAuthenticator {

	/** 已认证用户上下文（由 Bearer 过滤器写入 SecurityContext）。 */
	public record AuthenticatedUser(Long userId, String username, String clientType, long permVersion,
			Set<String> permissions, String accessToken) {
	}

	private final SessionStore sessionStore;

	private final UserFacade userFacade;

	private final RoleFacade roleFacade;

	private final PermissionFacade permissionFacade;

	private final TokenService tokenService;

	private final PermissionCacheStore permissionCacheStore;

	public SessionAuthenticator(SessionStore sessionStore, UserFacade userFacade, RoleFacade roleFacade,
			PermissionFacade permissionFacade, TokenService tokenService, PermissionCacheStore permissionCacheStore) {
		this.sessionStore = sessionStore;
		this.userFacade = userFacade;
		this.roleFacade = roleFacade;
		this.permissionFacade = permissionFacade;
		this.tokenService = tokenService;
		this.permissionCacheStore = permissionCacheStore;
	}

	public Optional<AuthenticatedUser> authenticate(String accessToken) {
		if (accessToken == null || accessToken.isBlank()) {
			return Optional.empty();
		}
		Optional<SessionInfo> found = sessionStore.find(accessToken);
		if (found.isEmpty()) {
			return Optional.empty();
		}
		SessionInfo session = found.get();
		Optional<UserFacade.UserAccount> userOpt = userFacade.findById(session.userId());
		if (userOpt.isEmpty() || userOpt.get().disabled()) {
			// 账号被删除/禁用：即时吊销会话
			sessionStore.remove(accessToken);
			return Optional.empty();
		}
		UserFacade.UserAccount user = userOpt.get();
		if (session.permVersion() != user.permVersion()) {
			session = session.withPermVersion(user.permVersion());
			tokenService.updateSessionPermVersion(session, user.permVersion());
		}
		Set<String> permissions = permissionsOf(user.id(), user.permVersion());
		String username = usernameOf(user.id());
		return Optional.of(new AuthenticatedUser(user.id(), username, session.clientType(), user.permVersion(),
				permissions, accessToken));
	}

	/**
	 * 权限码集合（先查带版本号的缓存；未命中或版本落后则回源重算并写入缓存）。
	 */
	public Set<String> permissionsOf(Long userId) {
		return userFacade.findById(userId)
			.map(user -> permissionsOf(user.id(), user.permVersion()))
			.orElse(Set.of());
	}

	/**
	 * 按指定权限版本读取/重算权限码集合。
	 */
	public Set<String> permissionsOf(Long userId, long permVersion) {
		Optional<PermissionCacheEntry> cached = permissionCacheStore.find(userId);
		if (cached.isPresent() && cached.get().version() == permVersion) {
			return cached.get().permissions();
		}
		Set<String> permissions = computePermissions(userId);
		permissionCacheStore.save(userId, permVersion, permissions);
		return permissions;
	}

	/**
	 * 权限码计算：超级管理员拥有全部已启用权限；普通用户为已启用角色权限并集。
	 */
	private Set<String> computePermissions(Long userId) {
		if (roleFacade.isSuperAdmin(userId)) {
			return permissionFacade.findAllEnabledCodes();
		}
		List<Long> roleIds = roleFacade.findEnabledRoleIdsByUserId(userId);
		if (roleIds.isEmpty()) {
			return Set.of();
		}
		return new LinkedHashSet<>(permissionFacade.findEnabledCodesByRoleIds(roleIds));
	}

	/**
	 * 用户名（password 身份的 provider_uid，未绑定密码时为空串）。
	 */
	public String usernameOf(Long userId) {
		return userFacade.listIdentities(userId)
			.stream()
			.filter(i -> "password".equals(i.provider()))
			.map(UserFacade.IdentityView::displayValue)
			.findFirst()
			.orElse("");
	}

}