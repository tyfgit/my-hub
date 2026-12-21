package com.myhub.api.system.admin.application;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.system.auth.application.LoginLogService;
import com.myhub.api.system.permission.application.PermissionFacade;
import com.myhub.api.system.user.application.UserFacade;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 后台权限树维护编排：新增/编辑/删除权限节点后全量递增用户权限版本，使所有会话即时重新装载权限。
 */
@Service
public class PermissionAdminService {

	/** 权限树节点。 */
	public record PermissionTreeNode(PermissionFacade.PermissionView permission, List<PermissionTreeNode> children) {
	}

	private final PermissionFacade permissionFacade;

	private final UserFacade userFacade;

	private final LoginLogService loginLogService;

	public PermissionAdminService(PermissionFacade permissionFacade, UserFacade userFacade,
			LoginLogService loginLogService) {
		this.permissionFacade = permissionFacade;
		this.userFacade = userFacade;
		this.loginLogService = loginLogService;
	}

	/**
	 * 构建权限树：按 parentId 分组，根节点 parentId 为 0（或缺失）。
	 */
	@Transactional(readOnly = true)
	public List<PermissionTreeNode> tree() {
		List<PermissionFacade.PermissionView> all = permissionFacade.findAll();
		Map<Long, List<PermissionFacade.PermissionView>> byParent = new LinkedHashMap<>();
		for (PermissionFacade.PermissionView p : all) {
			long parentId = p.parentId() == null ? 0L : p.parentId();
			byParent.computeIfAbsent(parentId, k -> new ArrayList<>()).add(p);
		}
		return buildNodes(byParent, 0L);
	}

	private List<PermissionTreeNode> buildNodes(Map<Long, List<PermissionFacade.PermissionView>> byParent,
			Long parentId) {
		List<PermissionFacade.PermissionView> children = byParent.getOrDefault(parentId, List.of());
		List<PermissionTreeNode> nodes = new ArrayList<>();
		for (PermissionFacade.PermissionView p : children) {
			nodes.add(new PermissionTreeNode(p, buildNodes(byParent, p.id())));
		}
		return nodes;
	}

	@Transactional
	public PermissionFacade.PermissionView create(PermissionFacade.PermissionInput input, String ip, String ua) {
		PermissionFacade.PermissionView created = permissionFacade.createPermission(input);
		userFacade.bumpAllPermissionVersions();
		loginLogService.recordAdminChange(null, created.code(), "PERMISSION", "创建权限 " + created.code(), ip, ua);
		return created;
	}

	@Transactional
	public PermissionFacade.PermissionView update(Long permissionId, PermissionFacade.PermissionInput input,
			String ip, String ua) {
		PermissionFacade.PermissionView updated = permissionFacade.updatePermission(permissionId, input);
		userFacade.bumpAllPermissionVersions();
		loginLogService.recordAdminChange(null, updated.code(), "PERMISSION", "编辑权限 " + updated.code(), ip, ua);
		return updated;
	}

	@Transactional
	public void delete(Long permissionId, String ip, String ua) {
		PermissionFacade.PermissionView existing = permissionFacade.findById(permissionId)
			.orElseThrow(() -> new BusinessException(ErrorCode.PERMISSION_NOT_FOUND));
		permissionFacade.deletePermission(permissionId);
		userFacade.bumpAllPermissionVersions();
		loginLogService.recordAdminChange(null, existing.code(), "PERMISSION", "删除权限 " + existing.code(), ip, ua);
	}

}