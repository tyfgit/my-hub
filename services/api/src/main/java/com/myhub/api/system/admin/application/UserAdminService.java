package com.myhub.api.system.admin.application;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.common.PageResult;
import com.myhub.api.system.auth.application.LoginLogService;
import com.myhub.api.system.auth.application.PasswordFacade;
import com.myhub.api.system.auth.application.TokenService;
import com.myhub.api.system.role.application.RoleFacade;
import com.myhub.api.system.user.application.UserFacade;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 后台用户管理编排：用户分页/详情/创建/资料/启停/删除/分配角色/强制下线。
 * 只经各模块 application 门面访问；权限变更通过递增 perm_version 即时生效。
 */
@Service
public class UserAdminService {

	/** 角色摘要（用户列表内嵌）。 */
	public record RoleSummary(Long id, String code, String name, boolean enabled) {
	}

	/** 后台用户视图。 */
	public record UserAdminView(Long id, String username, String nickname, String avatarUrl, String status,
			List<RoleSummary> roles, LocalDateTime lastLoginAt, LocalDateTime createdAt) {
	}

	/** 创建用户命令。 */
	public record CreateUserCommand(String username, String password, String nickname, String avatarUrl,
			List<Long> roleIds) {
	}

	/** 更新用户资料命令。 */
	public record UpdateUserCommand(String nickname, String avatarUrl) {
	}

	private final UserFacade userFacade;

	private final RoleFacade roleFacade;

	private final PasswordFacade passwordFacade;

	private final TokenService tokenService;

	private final LoginLogService loginLogService;

	private final Clock clock;

	public UserAdminService(UserFacade userFacade, RoleFacade roleFacade, PasswordFacade passwordFacade,
			TokenService tokenService, LoginLogService loginLogService, Clock clock) {
		this.userFacade = userFacade;
		this.roleFacade = roleFacade;
		this.passwordFacade = passwordFacade;
		this.tokenService = tokenService;
		this.loginLogService = loginLogService;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public PageResult<UserAdminView> search(String keyword, String status, int page, int size) {
		PageResult<UserFacade.UserAccount> users = userFacade.searchUsers(keyword, status, page, size);
		List<UserAdminView> views = users.list().stream().map(this::toView).toList();
		return PageResult.of(views, users.total(), users.page(), users.size());
	}

	@Transactional(readOnly = true)
	public UserAdminView get(Long userId) {
		return userFacade.findById(userId).map(this::toView).orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
	}

	/**
	 * 创建用户：用户名与密码走统一安全策略，密码 Argon2id 哈希存储。
	 */
	@Transactional
	public UserAdminView create(CreateUserCommand command, Long actorId, String ip, String ua) {
		String username = passwordFacade.validateAndNormalizeUsername(command.username());
		passwordFacade.validatePassword(command.password());
		String nickname = command.nickname() == null || command.nickname().isBlank() ? username
				: requireNickname(command.nickname());
		String avatarUrl = limit(command.avatarUrl(), 255, "头像地址");
		List<Long> roleIds = distinct(command.roleIds());
		if (!roleIds.isEmpty() && roleFacade.findRolesByIds(roleIds).size() != roleIds.size()) {
			throw new BusinessException(ErrorCode.ROLE_NOT_FOUND);
		}
		LocalDateTime now = LocalDateTime.now(clock);
		UserFacade.UserAccount created = userFacade.createUser(new UserFacade.CreateUserCommand(nickname, "password",
				username, passwordFacade.encode(command.password()), now));
		if (!roleIds.isEmpty()) {
			roleFacade.assignRolesToUser(created.id(), roleIds);
		}
		loginLogService.recordAdminChange(created.id(), username, "USER", "创建用户并分配角色", ip, ua);
		return get(created.id());
	}

	@Transactional
	public UserAdminView updateProfile(Long userId, UpdateUserCommand command, Long actorId, String ip, String ua) {
		UserFacade.UserAccount user = loadUser(userId);
		String nickname = requireNickname(command.nickname());
		String avatarUrl = limit(command.avatarUrl(), 255, "头像地址");
		userFacade.updateProfile(userId, nickname, avatarUrl);
		loginLogService.recordAdminChange(userId, usernameOf(userId), "USER", "更新用户资料", ip, ua);
		return get(userId);
	}

	/**
	 * 启停用户：禁用后即时吊销其全部会话；不能禁用当前登录账号。
	 */
	@Transactional
	public UserAdminView changeStatus(Long userId, String statusCode, Long actorId, String ip, String ua) {
		UserFacade.UserAccount user = loadUser(userId);
		String target = parseStatus(statusCode);
		if (target.equals(user.status())) {
			return get(userId);
		}
		if ("DISABLED".equals(target) && userId.equals(actorId)) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "不能禁用当前登录账号");
		}
		userFacade.changeStatus(userId, target);
		if ("DISABLED".equals(target)) {
			tokenService.kickAll(userId);
			userFacade.bumpPermissionVersion(userId);
		}
		loginLogService.recordAdminChange(userId, usernameOf(userId), "USER",
				"NORMAL".equals(target) ? "启用用户" : "禁用用户并强制下线", ip, ua);
		return get(userId);
	}

	/**
	 * 删除用户（逻辑删除）：解除角色、吊销会话；不能删除当前登录账号。
	 */
	@Transactional
	public void delete(Long userId, Long actorId, String ip, String ua) {
		loadUser(userId);
		if (userId.equals(actorId)) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "不能删除当前登录账号");
		}
		String username = usernameOf(userId);
		tokenService.kickAll(userId);
		roleFacade.removeAllRolesForUser(userId);
		userFacade.softDeleteUser(userId);
		loginLogService.recordAdminChange(userId, username, "USER", "删除用户", ip, ua);
	}

	/**
	 * 全量分配用户角色（多角色权限取并集）；变更后递增权限版本即时生效。
	 */
	@Transactional
	public UserAdminView assignRoles(Long userId, List<Long> roleIds, Long actorId, String ip, String ua) {
		loadUser(userId);
		List<Long> target = distinct(roleIds);
		List<RoleFacade.RoleView> roles = roleFacade.findRolesByIds(target);
		if (roles.size() != target.size()) {
			throw new BusinessException(ErrorCode.ROLE_NOT_FOUND);
		}
		boolean changed = roleFacade.assignRolesToUser(userId, target);
		if (changed) {
			userFacade.bumpPermissionVersion(userId);
			String codes = roles.stream().map(RoleFacade.RoleView::code).collect(Collectors.joining(","));
			loginLogService.recordAdminChange(userId, usernameOf(userId), "USER", "分配角色：" + codes, ip, ua);
		}
		return get(userId);
	}

	/**
	 * 强制下线：删除该用户全部 Redis 会话并吊销全部刷新令牌。
	 */
	@Transactional
	public void kickAll(Long userId, Long actorId, String ip, String ua) {
		loadUser(userId);
		tokenService.kickAll(userId);
		loginLogService.recordAdminChange(userId, usernameOf(userId), "SESSION", "强制下线全部会话", ip, ua);
	}

	private UserFacade.UserAccount loadUser(Long userId) {
		return userFacade.findById(userId).orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
	}

	private String usernameOf(Long userId) {
		return userFacade.listIdentities(userId)
			.stream()
			.filter(i -> "password".equals(i.provider()))
			.map(UserFacade.IdentityView::displayValue)
			.findFirst()
			.orElse("");
	}

	private UserAdminView toView(UserFacade.UserAccount user) {
		List<UserFacade.IdentityView> identities = userFacade.listIdentities(user.id());
		String username = identities.stream()
			.filter(i -> "password".equals(i.provider()))
			.map(UserFacade.IdentityView::displayValue)
			.findFirst()
			.orElse("");
		List<RoleSummary> roles = roleFacade.findRolesByIds(roleFacade.findRoleIdsByUserId(user.id()))
			.stream()
			.map(r -> new RoleSummary(r.id(), r.code(), r.name(), r.enabled()))
			.toList();
		return new UserAdminView(user.id(), username, user.nickname(), user.avatarUrl(), user.status(), roles,
				user.lastLoginAt(), user.createdAt());
	}

	private static List<Long> distinct(List<Long> roleIds) {
		if (roleIds == null) {
			return List.of();
		}
		return List.copyOf(new LinkedHashSet<>(roleIds));
	}

	private static String requireNickname(String raw) {
		String nickname = raw == null ? "" : raw.trim();
		if (nickname.isEmpty() || nickname.length() > 32) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "昵称不能为空且不超过 32 个字符");
		}
		return nickname;
	}

	private static String limit(String raw, int max, String label) {
		if (raw == null) {
			return null;
		}
		String trimmed = raw.trim();
		if (trimmed.isEmpty()) {
			return null;
		}
		if (trimmed.length() > max) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, label + "不能超过 " + max + " 个字符");
		}
		return trimmed;
	}

	private static String parseStatus(String statusCode) {
		String value = statusCode == null ? "" : statusCode.trim();
		if (!"NORMAL".equals(value) && !"DISABLED".equals(value)) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "用户状态取值不合法");
		}
		return value;
	}

}