package com.myhub.api.system.admin.api;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.config.CoreConfig;
import com.myhub.api.system.admin.application.PermissionAdminService;
import com.myhub.api.system.admin.application.RoleAdminService;
import com.myhub.api.system.admin.application.UserAdminService;
import com.myhub.api.system.auth.application.LoginLogService;
import com.myhub.api.system.permission.application.PermissionFacade;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 管理端视图 → DTO 映射（集中放在 api 层）。
 */
final class AdminMapper {

	private AdminMapper() {
	}

	static AdminDtos.UserAdminResponse toUser(UserAdminService.UserAdminView v) {
		List<AdminDtos.RoleSummaryResponse> roles = v.roles()
			.stream()
			.map(r -> new AdminDtos.RoleSummaryResponse(str(r.id()), r.code(), r.name(), r.enabled()))
			.toList();
		return new AdminDtos.UserAdminResponse(str(v.id()), v.username(), v.nickname(), v.avatarUrl(), v.status(),
				roles, toOffset(v.lastLoginAt()), toOffset(v.createdAt()));
	}

	static AdminDtos.RoleAdminResponse toRole(RoleAdminService.RoleAdminView v) {
		return new AdminDtos.RoleAdminResponse(str(v.id()), v.code(), v.name(), v.dataScope(), v.builtin(),
				v.status(), v.enabled(), v.remark(), v.userCount(), toOffset(v.createdAt()));
	}

	static AdminDtos.RoleOptionResponse toRoleOption(RoleAdminService.RoleOptionView v) {
		return new AdminDtos.RoleOptionResponse(str(v.id()), v.code(), v.name(), v.enabled(), v.builtin());
	}

	static AdminDtos.PermissionResponse toPermission(PermissionFacade.PermissionView v) {
		return new AdminDtos.PermissionResponse(str(v.id()), v.parentId() == null ? "0" : str(v.parentId()), v.type(),
				v.code(), v.name(), v.path(), v.component(), v.icon(), v.sort(), v.enabled(),
				toOffset(v.createdAt()));
	}

	static AdminDtos.PermissionNodeResponse toPermissionNode(PermissionAdminService.PermissionTreeNode node) {
		List<AdminDtos.PermissionNodeResponse> children = node.children()
			.stream()
			.map(AdminMapper::toPermissionNode)
			.toList();
		return new AdminDtos.PermissionNodeResponse(toPermission(node.permission()), children);
	}

	static AdminDtos.LoginLogResponse toLoginLog(LoginLogService.LoginLogView v) {
		return new AdminDtos.LoginLogResponse(str(v.id()), v.userId() == null ? null : str(v.userId()),
				v.usernameMasked(), v.action(), v.loginType(), v.clientType(), v.ip(), v.ua(), v.result(),
				v.failureCode(), v.detail(), toOffset(v.createdAt()));
	}

	/**
	 * 解析字符串化雪花 ID 列表；非法格式抛 BAD_REQUEST。
	 */
	static List<Long> parseIds(List<String> raw) {
		if (raw == null || raw.isEmpty()) {
			return List.of();
		}
		List<Long> ids = new ArrayList<>(raw.size());
		for (String item : raw) {
			if (item == null || item.isBlank()) {
				continue;
			}
			ids.add(parseId(item));
		}
		return ids;
	}

	static Long parseId(String raw) {
		try {
			long id = Long.parseLong(raw.trim());
			if (id <= 0) {
				throw new NumberFormatException("non-positive id");
			}
			return id;
		}
		catch (RuntimeException ex) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "ID 格式不合法");
		}
	}

	private static String str(Long id) {
		return id == null ? null : String.valueOf(id);
	}

	private static OffsetDateTime toOffset(LocalDateTime at) {
		return at == null ? null : at.atZone(CoreConfig.ZONE).toOffsetDateTime();
	}

}