package com.myhub.api.system.admin.application;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.common.PageResult;
import com.myhub.api.system.auth.application.LoginLogService;
import com.myhub.api.system.permission.application.PermissionFacade;
import com.myhub.api.system.role.application.RoleFacade;
import com.myhub.api.system.user.application.UserFacade;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 后台角色管理编排：角色 CRUD、角色授权、受影响用户权限版本递增（即时生效）与审计。
 */
@Service
public class RoleAdminService {

	/** 角色管理视图（含在用用户数）。 */
	public record RoleAdminView(Long id, String code, String name, int dataScope, boolean builtin, String status,
			boolean enabled, String remark, long userCount, LocalDateTime createdAt) {
	}

	/** 角色下拉选项。 */
	public record RoleOptionView(Long id, String code, String name, boolean enabled, boolean builtin) {
	}

	private final RoleFacade roleFacade;

	private final PermissionFacade permissionFacade;

	private final UserFacade userFacade;

	private final LoginLogService loginLogService;

	public RoleAdminService(RoleFacade roleFacade, PermissionFacade permissionFacade, UserFacade userFacade,
			LoginLogService loginLogService) {
		this.roleFacade = roleFacade;
		this.permissionFacade = permissionFacade;
		this.userFacade = userFacade;
		this.loginLogService = loginLogService;
	}

	@Transactional(readOnly = true)
	public PageResult<RoleAdminView> search(String keyword, String status, int page, int size) {
		PageResult<RoleFacade.RoleView> roles = roleFacade.searchRoles(keyword, status, page, size);
		List<RoleAdminView> views = roles.list().stream().map(this::toView).toList();
		return PageResult.of(views, roles.total(), roles.page(), roles.size());
	}

	@Transactional(readOnly = true)
	public List<RoleOptionView> listOptions() {
		return roleFacade.listRoles().stream().map(r -> new RoleOptionView(r.id(), r.code(), r.name(), r.enabled(), r.builtin())).toList();
	}

	@Transactional(readOnly = true)
	public RoleAdminView get(Long roleId) {
		return roleFacade.findRoleById(roleId)
			.map(this::toView)
			.orElseThrow(() -> new BusinessException(ErrorCode.ROLE_NOT_FOUND));
	}

	@Transactional(readOnly = true)
	public List<Long> permissionIdsOf(Long roleId) {
		requireRole(roleId);
		return permissionFacade.findPermissionIdsByRoleId(roleId);
	}

	@Transactional
	public RoleAdminView create(String code, String name, int dataScope, String remark, String ip, String ua) {
		RoleFacade.RoleView created = roleFacade.createRole(code, name, dataScope, remark);
		loginLogService.recordAdminChange(null, created.code(), "ROLE", "创建角色 " + created.code(), ip, ua);
		return toView(created);
	}

	/**
	 * 编辑角色；状态变化（启用↔停用）时递增角色下所有用户的权限版本。
	 */
	@Transactional
	public RoleAdminView update(Long roleId, String name, int dataScope, String status, String remark, String ip,
			String ua) {
		RoleFacade.RoleView before = requireRole(roleId);
		RoleFacade.RoleView updated = roleFacade.updateRole(roleId, name, dataScope, status, remark);
		if (!before.status().equals(updated.status())) {
			bumpUsersOfRole(roleId);
		}
		loginLogService.recordAdminChange(null, updated.code(), "ROLE", "编辑角色 " + updated.code(), ip, ua);
		return toView(updated);
	}

	/**
	 * 删除角色：内置角色与仍有用户引用的角色不可删除；同时清理角色授权。
	 */
	@Transactional
	public void delete(Long roleId, String ip, String ua) {
		RoleFacade.RoleView role = requireRole(roleId);
		roleFacade.deleteRole(roleId);
		permissionFacade.removeAllPermissionsForRole(roleId);
		loginLogService.recordAdminChange(null, role.code(), "ROLE", "删除角色 " + role.code(), ip, ua);
	}

	/**
	 * 全量替换角色授权（内置角色不可改）；递增角色下用户权限版本，使其下一次请求即时生效。
	 */
	@Transactional
	public List<Long> assignPermissions(Long roleId, List<Long> permissionIds, String ip, String ua) {
		RoleFacade.RoleView role = requireRole(roleId);
		if (role.builtin()) {
			throw new BusinessException(ErrorCode.BUILTIN_ROLE);
		}
		List<Long> target = permissionIds == null ? List.of() : permissionIds.stream().distinct().toList();
		boolean changed = permissionFacade.replaceRolePermissions(roleId, target);
		if (changed) {
			bumpUsersOfRole(roleId);
			loginLogService.recordAdminChange(null, role.code(), "ROLE",
					"更新角色授权 " + role.code() + "（" + target.size() + " 项）", ip, ua);
		}
		return permissionFacade.findPermissionIdsByRoleId(roleId);
	}

	private RoleFacade.RoleView requireRole(Long roleId) {
		return roleFacade.findRoleById(roleId).orElseThrow(() -> new BusinessException(ErrorCode.ROLE_NOT_FOUND));
	}

	private void bumpUsersOfRole(Long roleId) {
		for (Long userId : roleFacade.findUserIdsByRoleId(roleId)) {
			userFacade.bumpPermissionVersion(userId);
		}
	}

	private RoleAdminView toView(RoleFacade.RoleView r) {
		return new RoleAdminView(r.id(), r.code(), r.name(), r.dataScope(), r.builtin(), r.status(), r.enabled(),
				r.remark(), roleFacade.countUsersByRoleId(r.id()), r.createdAt());
	}

}