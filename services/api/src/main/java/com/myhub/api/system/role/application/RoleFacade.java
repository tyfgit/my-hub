package com.myhub.api.system.role.application;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.common.PageResult;
import com.myhub.api.common.SnowflakeIdGenerator;
import com.myhub.api.system.role.domain.Role;
import com.myhub.api.system.role.domain.RoleRepository;
import com.myhub.api.system.role.domain.RoleStatus;
import com.myhub.api.system.role.domain.UserRoleRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

/**
 * 角色模块对外门面（其他业务模块只允许通过本类访问 role 模块；入出参不暴露 domain 类型）。
 */
@Service
public class RoleFacade {

	/** 角色视图。 */
	public record RoleView(Long id, String code, String name, int dataScope, boolean builtin, String status,
			boolean enabled, String remark, LocalDateTime createdAt) {
	}

	private final RoleRepository roleRepository;

	private final UserRoleRepository userRoleRepository;

	private final SnowflakeIdGenerator idGenerator;

	public RoleFacade(RoleRepository roleRepository, UserRoleRepository userRoleRepository,
			SnowflakeIdGenerator idGenerator) {
		this.roleRepository = roleRepository;
		this.userRoleRepository = userRoleRepository;
		this.idGenerator = idGenerator;
	}

	@Transactional(readOnly = true)
	public List<Long> findRoleIdsByUserId(Long userId) {
		return userRoleRepository.findRoleIdsByUserId(userId);
	}

	/**
	 * 用户当前生效（已启用）的角色 ID 列表。
	 */
	@Transactional(readOnly = true)
	public List<Long> findEnabledRoleIdsByUserId(Long userId) {
		List<Long> roleIds = userRoleRepository.findRoleIdsByUserId(userId);
		return roleRepository.findByIds(roleIds).stream().filter(Role::enabled).map(Role::id).toList();
	}

	@Transactional(readOnly = true)
	public List<RoleView> findRolesByIds(Collection<Long> ids) {
		return roleRepository.findByIds(ids).stream().map(RoleFacade::toView).toList();
	}

	@Transactional(readOnly = true)
	public Optional<RoleView> findRoleById(Long roleId) {
		return roleRepository.findById(roleId).map(RoleFacade::toView);
	}

	@Transactional(readOnly = true)
	public Optional<RoleView> findRoleByCode(String code) {
		return roleRepository.findByCode(code).map(RoleFacade::toView);
	}

	@Transactional(readOnly = true)
	public boolean isSuperAdmin(Long userId) {
		return roleRepository.findByIds(userRoleRepository.findRoleIdsByUserId(userId))
			.stream()
			.anyMatch(role -> role.enabled() && Role.SUPER_ADMIN_CODE.equals(role.code()));
	}

	/**
	 * 全量替换用户角色；roleIds 必须全部存在（否则 ROLE_NOT_FOUND）。返回是否产生变更。
	 */
	@Transactional
	public boolean assignRolesToUser(Long userId, Collection<Long> roleIds) {
		List<Long> target = new ArrayList<>(new LinkedHashSet<>(roleIds));
		if (!target.isEmpty()) {
			List<Role> roles = roleRepository.findByIds(target);
			if (roles.size() != target.size()) {
				throw new BusinessException(ErrorCode.ROLE_NOT_FOUND);
			}
		}
		return userRoleRepository.replaceUserRoles(userId, target);
	}

	@Transactional
	public void removeAllRolesForUser(Long userId) {
		userRoleRepository.removeAllByUserId(userId);
	}

	@Transactional(readOnly = true)
	public long countUsersByRoleId(Long roleId) {
		return userRoleRepository.countByRoleId(roleId);
	}

	@Transactional(readOnly = true)
	public List<Long> findUserIdsByRoleId(Long roleId) {
		return userRoleRepository.findUserIdsByRoleId(roleId);
	}

	@Transactional(readOnly = true)
	public PageResult<RoleView> searchRoles(String keyword, String statusCode, int page, int size) {
		RoleStatus status = parseStatus(statusCode);
		PageResult<Role> result = roleRepository.search(keyword, status, page, size);
		return PageResult.of(result.list().stream().map(RoleFacade::toView).toList(), result.total(),
				result.page(), result.size());
	}

	@Transactional(readOnly = true)
	public List<RoleView> listRoles() {
		return roleRepository.findAllOrdered().stream().map(RoleFacade::toView).toList();
	}

	/**
	 * 创建角色：编码大写归一、唯一；新角色默认启用、非内置。
	 */
	@Transactional
	public RoleView createRole(String code, String name, int dataScope, String remark) {
		String normalizedCode = code == null ? "" : code.trim();
		if (!normalizedCode.matches(ROLE_CODE_REGEX)) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "角色编码需为 2–64 位大写字母、数字或下划线，且以字母开头");
		}
		if (roleRepository.findByCode(normalizedCode).isPresent()) {
			throw new BusinessException(ErrorCode.ROLE_CODE_TAKEN);
		}
		Role role = new Role(idGenerator.nextId(), normalizedCode, requireName(name), validateDataScope(dataScope),
				false, RoleStatus.ENABLED, blankToNull(remark), null);
		return toView(roleRepository.insert(role));
	}

	/**
	 * 编辑角色（内置角色不可修改）；编码创建后不可变更。
	 */
	@Transactional
	public RoleView updateRole(Long roleId, String name, int dataScope, String statusCode, String remark) {
		Role existing = roleRepository.findById(roleId)
			.orElseThrow(() -> new BusinessException(ErrorCode.ROLE_NOT_FOUND));
		if (existing.builtin()) {
			throw new BusinessException(ErrorCode.BUILTIN_ROLE);
		}
		RoleStatus status = parseStatus(statusCode);
		roleRepository.update(roleId, requireName(name), validateDataScope(dataScope), status, blankToNull(remark));
		return toView(roleRepository.findById(roleId).orElseThrow(() -> new BusinessException(ErrorCode.ROLE_NOT_FOUND)));
	}

	/**
	 * 删除角色：内置角色与仍被用户引用的角色不可删除。
	 */
	@Transactional
	public void deleteRole(Long roleId) {
		Role existing = roleRepository.findById(roleId)
			.orElseThrow(() -> new BusinessException(ErrorCode.ROLE_NOT_FOUND));
		if (existing.builtin()) {
			throw new BusinessException(ErrorCode.BUILTIN_ROLE);
		}
		if (userRoleRepository.countByRoleId(roleId) > 0) {
			throw new BusinessException(ErrorCode.ROLE_IN_USE);
		}
		roleRepository.softDelete(roleId);
	}

	private static final String ROLE_CODE_REGEX = "^[A-Z][A-Z0-9_]{1,63}$";

	private static String requireName(String name) {
		if (name == null || name.isBlank()) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "角色名称不能为空");
		}
		String trimmed = name.trim();
		if (trimmed.length() > 64) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "角色名称不能超过 64 个字符");
		}
		return trimmed;
	}

	private static int validateDataScope(int dataScope) {
		if (dataScope < 1 || dataScope > 9) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "数据范围取值不合法");
		}
		return dataScope;
	}

	private static RoleStatus parseStatus(String statusCode) {
		if (statusCode == null || statusCode.isBlank()) {
			return null;
		}
		try {
			return RoleStatus.valueOf(statusCode);
		}
		catch (IllegalArgumentException ex) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "角色状态取值不合法");
		}
	}

	private static String blankToNull(String value) {
		if (value == null) {
			return null;
		}
		String trimmed = value.trim();
		if (trimmed.isEmpty()) {
			return null;
		}
		if (trimmed.length() > 255) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "备注不能超过 255 个字符");
		}
		return trimmed;
	}

	private static RoleView toView(Role role) {
		return new RoleView(role.id(), role.code(), role.name(), role.dataScope(), role.builtin(),
				role.status().name(), role.enabled(), role.remark(), role.createdAt());
	}

}