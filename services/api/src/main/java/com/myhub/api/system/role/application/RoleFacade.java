package com.myhub.api.system.role.application;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.system.role.domain.Role;
import com.myhub.api.system.role.domain.RoleRepository;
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

	public RoleFacade(RoleRepository roleRepository, UserRoleRepository userRoleRepository) {
		this.roleRepository = roleRepository;
		this.userRoleRepository = userRoleRepository;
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

	private static RoleView toView(Role role) {
		return new RoleView(role.id(), role.code(), role.name(), role.dataScope(), role.builtin(),
				role.status().name(), role.enabled(), role.remark(), role.createdAt());
	}

}