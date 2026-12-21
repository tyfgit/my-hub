package com.myhub.api.system.permission.application;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.common.SnowflakeIdGenerator;
import com.myhub.api.system.permission.domain.Permission;
import com.myhub.api.system.permission.domain.PermissionRepository;
import com.myhub.api.system.permission.domain.PermissionType;
import com.myhub.api.system.permission.domain.RolePermissionRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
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

	private final SnowflakeIdGenerator idGenerator;

	public PermissionFacade(PermissionRepository permissionRepository,
			RolePermissionRepository rolePermissionRepository, SnowflakeIdGenerator idGenerator) {
		this.permissionRepository = permissionRepository;
		this.rolePermissionRepository = rolePermissionRepository;
		this.idGenerator = idGenerator;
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

	/** 权限维护入参（新增/编辑共用）；parentId 为 null 或 0 表示根节点。 */
	public record PermissionInput(Long parentId, String type, String code, String name, String path,
			String component, String icon, Integer sort, Boolean enabled) {
	}

	@Transactional(readOnly = true)
	public List<PermissionView> findAll() {
		return permissionRepository.findAllOrdered().stream().map(PermissionFacade::toView).toList();
	}

	@Transactional(readOnly = true)
	public Optional<PermissionView> findById(Long permissionId) {
		return permissionRepository.findById(permissionId).map(PermissionFacade::toView);
	}

	/**
	 * 新增权限节点：编码唯一、父节点必须存在；新节点默认启用。
	 */
	@Transactional
	public PermissionView createPermission(PermissionInput input) {
		String type = parseType(input.type());
		String code = requireCode(input.code());
		if (permissionRepository.findByCode(code).isPresent()) {
			throw new BusinessException(ErrorCode.PERMISSION_CODE_TAKEN);
		}
		long parentId = normalizeParent(input.parentId());
		if (parentId != 0L && permissionRepository.findById(parentId).isEmpty()) {
			throw new BusinessException(ErrorCode.PARENT_PERMISSION_INVALID);
		}
		Permission permission = new Permission(idGenerator.nextId(), parentId, PermissionType.fromCode(type), code,
				requireName(input.name()), limit(input.path(), 255, "路由路径"), limit(input.component(), 255, "组件标识"),
				limit(input.icon(), 64, "图标"), input.sort() == null ? 0 : input.sort(),
				input.enabled() == null || input.enabled(), null);
		return toView(permissionRepository.insert(permission));
	}

	/**
	 * 编辑权限节点：编码唯一（排除自身）；父节点必须存在且不能形成环。
	 */
	@Transactional
	public PermissionView updatePermission(Long permissionId, PermissionInput input) {
		Permission existing = permissionRepository.findById(permissionId)
			.orElseThrow(() -> new BusinessException(ErrorCode.PERMISSION_NOT_FOUND));
		String type = parseType(input.type());
		String code = requireCode(input.code());
		permissionRepository.findByCode(code).ifPresent(other -> {
			if (!other.id().equals(permissionId)) {
				throw new BusinessException(ErrorCode.PERMISSION_CODE_TAKEN);
			}
		});
		long parentId = normalizeParent(input.parentId());
		if (parentId != 0L) {
			if (parentId == permissionId) {
				throw new BusinessException(ErrorCode.PARENT_PERMISSION_INVALID);
			}
			if (permissionRepository.findById(parentId).isEmpty()) {
				throw new BusinessException(ErrorCode.PARENT_PERMISSION_INVALID);
			}
			ensureNoCycle(permissionId, parentId);
		}
		permissionRepository.update(existing.id(), parentId, PermissionType.fromCode(type), code,
				requireName(input.name()), limit(input.path(), 255, "路由路径"), limit(input.component(), 255, "组件标识"),
				limit(input.icon(), 64, "图标"), input.sort() == null ? 0 : input.sort(),
				input.enabled() == null || input.enabled());
		return permissionRepository.findById(permissionId).map(PermissionFacade::toView)
			.orElseThrow(() -> new BusinessException(ErrorCode.PERMISSION_NOT_FOUND));
	}

	/**
	 * 删除权限节点：存在子节点或被角色引用时不可删除。
	 */
	@Transactional
	public void deletePermission(Long permissionId) {
		permissionRepository.findById(permissionId)
			.orElseThrow(() -> new BusinessException(ErrorCode.PERMISSION_NOT_FOUND));
		if (permissionRepository.existsChild(permissionId)) {
			throw new BusinessException(ErrorCode.PERMISSION_IN_USE, "存在子节点，无法删除");
		}
		if (rolePermissionRepository.countByPermissionId(permissionId) > 0) {
			throw new BusinessException(ErrorCode.PERMISSION_IN_USE, "权限已被角色引用，无法删除");
		}
		permissionRepository.softDelete(permissionId);
	}

	private void ensureNoCycle(Long permissionId, Long startParentId) {
		Long cursor = startParentId;
		int hops = 0;
		while (cursor != null && cursor != 0L && hops++ < 100) {
			if (cursor.equals(permissionId)) {
				throw new BusinessException(ErrorCode.PARENT_PERMISSION_INVALID, "父级不能是自身或其子节点");
			}
			cursor = permissionRepository.findById(cursor).map(Permission::parentId).orElse(0L);
		}
	}

	private static String parseType(String raw) {
		if (raw == null || raw.isBlank()) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "权限类型不能为空");
		}
		try {
			return PermissionType.fromCode(raw.trim()).name();
		}
		catch (IllegalArgumentException ex) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "权限类型不合法");
		}
	}

	private static long normalizeParent(Long parentId) {
		return parentId == null ? 0L : parentId;
	}

	private static String requireCode(String raw) {
		String code = raw == null ? "" : raw.trim();
		if (code.length() > 128 || !code.matches("^[a-z][a-z0-9]*(:[a-z0-9-]+)*$")) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "权限码需为小写字母、数字、冒号或连字符，且以字母开头");
		}
		return code;
	}

	private static String requireName(String raw) {
		String name = raw == null ? "" : raw.trim();
		if (name.isEmpty() || name.length() > 64) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "权限名称不能为空且不超过 64 个字符");
		}
		return name;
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

	private static PermissionView toView(Permission p) {
		return new PermissionView(p.id(), p.parentId(), p.type().name(), p.code(), p.name(), p.path(), p.component(),
				p.icon(), p.sort(), p.enabled(), p.createdAt());
	}

}