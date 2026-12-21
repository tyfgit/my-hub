package com.myhub.api.system.permission.application;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.system.permission.domain.Permission;
import com.myhub.api.system.permission.domain.PermissionRepository;
import com.myhub.api.system.permission.domain.RolePermissionRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 权限模块对外门面（其他业务模块只允许通过本类访问 permission 模块；入出参不暴露 domain 类型）。
 */
@Service
public class PermissionFacade {

	/** 权限视图。 */
	public record PermissionView(Long id, Long parentId, String type, String code, String name, String path,
			String component, String icon, int sort, boolean enabled, LocalDateTime createdAt) {
	}

	private final PermissionRepository permissionRepository;

	private final RolePermissionRepository rolePermissionRepository;

	public PermissionFacade(PermissionRepository permissionRepository,
			RolePermissionRepository rolePermissionRepository) {
		this.permissionRepository = permissionRepository;
		this.rolePermissionRepository = rolePermissionRepository;
	}

	/**
	 * 给定角色集合（应为已启用角色）对应的所有已启用权限编码（去重）。
	 */
	@Transactional(readOnly = true)
	public Set<String> findEnabledCodesByRoleIds(Collection<Long> roleIds) {
		List<Long> permissionIds = rolePermissionRepository.findPermissionIdsByRoleIds(roleIds);
		if (permissionIds.isEmpty()) {
			return Set.of();
		}
		return permissionRepository.findByIds(permissionIds)
			.stream()
			.filter(Permission::enabled)
			.map(Permission::code)
			.collect(Collectors.toCollection(LinkedHashSet::new));
	}

	/** 全部已启用权限编码（超级管理员拥有全部权限用）。 */
	@Transactional(readOnly = true)
	public Set<String> findAllEnabledCodes() {
		return permissionRepository.findAllOrdered()
			.stream()
			.filter(Permission::enabled)
			.map(Permission::code)
			.collect(Collectors.toCollection(LinkedHashSet::new));
	}

	@Transactional(readOnly = true)
	public List<PermissionView> findByIds(Collection<Long> ids) {
		return permissionRepository.findByIds(ids).stream().map(PermissionFacade::toView).toList();
	}

	@Transactional(readOnly = true)
	public List<Long> findPermissionIdsByRoleId(Long roleId) {
		return rolePermissionRepository.findPermissionIdsByRoleId(roleId);
	}

	/**
	 * 全量替换角色授权；权限 ID 必须全部存在且已启用（否则 PERMISSION_NOT_FOUND）。返回是否产生变更。
	 */
	@Transactional
	public boolean replaceRolePermissions(Long roleId, Collection<Long> permissionIds) {
		List<Long> target = List.copyOf(new LinkedHashSet<>(permissionIds));
		if (!target.isEmpty()) {
			List<Permission> found = permissionRepository.findByIds(target);
			long enabledCount = found.stream().filter(Permission::enabled).count();
			if (enabledCount != target.size()) {
				throw new BusinessException(ErrorCode.PERMISSION_NOT_FOUND, "存在无效或已停用的权限");
			}
		}
		return rolePermissionRepository.replaceRolePermissions(roleId, target);
	}

	@Transactional
	public void removeAllPermissionsForRole(Long roleId) {
		rolePermissionRepository.removeAllByRoleId(roleId);
	}

	@Transactional(readOnly = true)
	public long countRoleReferences(Long permissionId) {
		return rolePermissionRepository.countByPermissionId(permissionId);
	}

	private static PermissionView toView(Permission p) {
		return new PermissionView(p.id(), p.parentId(), p.type().name(), p.code(), p.name(), p.path(), p.component(),
				p.icon(), p.sort(), p.enabled(), p.createdAt());
	}

}