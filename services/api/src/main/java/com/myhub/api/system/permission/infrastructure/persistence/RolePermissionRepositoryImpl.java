package com.myhub.api.system.permission.infrastructure.persistence;

import com.myhub.api.common.SnowflakeIdGenerator;
import com.myhub.api.system.permission.domain.RolePermissionRepository;

import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * RolePermissionRepository 的 JPA 实现。
 */
@Repository
public class RolePermissionRepositoryImpl implements RolePermissionRepository {

	private final RolePermissionJpaRepository jpa;

	private final SnowflakeIdGenerator idGenerator;

	public RolePermissionRepositoryImpl(RolePermissionJpaRepository jpa, SnowflakeIdGenerator idGenerator) {
		this.jpa = jpa;
		this.idGenerator = idGenerator;
	}

	@Override
	public List<Long> findPermissionIdsByRoleId(Long roleId) {
		return jpa.findByRoleIdAndDeleted(roleId, 0L)
			.stream()
			.map(RolePermissionJpaEntity::getPermissionId)
			.toList();
	}

	@Override
	public List<Long> findPermissionIdsByRoleIds(Collection<Long> roleIds) {
		if (roleIds == null || roleIds.isEmpty()) {
			return List.of();
		}
		return jpa.findByRoleIdInAndDeleted(roleIds, 0L)
			.stream()
			.map(RolePermissionJpaEntity::getPermissionId)
			.distinct()
			.toList();
	}

	@Override
	public boolean replaceRolePermissions(Long roleId, Collection<Long> permissionIds) {
		Set<Long> target = new LinkedHashSet<>(permissionIds);
		List<RolePermissionJpaEntity> current = jpa.findByRoleIdAndDeleted(roleId, 0L);
		Set<Long> currentIds = current.stream()
			.map(RolePermissionJpaEntity::getPermissionId)
			.collect(Collectors.toSet());

		List<Long> toRemoveIds = current.stream()
			.filter(e -> !target.contains(e.getPermissionId()))
			.map(RolePermissionJpaEntity::getId)
			.toList();
		List<Long> toAddPermIds = target.stream().filter(id -> !currentIds.contains(id)).toList();
		if (toRemoveIds.isEmpty() && toAddPermIds.isEmpty()) {
			return false;
		}
		if (!toRemoveIds.isEmpty()) {
			jpa.softDeleteByIds(toRemoveIds);
		}
		List<RolePermissionJpaEntity> inserts = new ArrayList<>();
		for (Long permissionId : toAddPermIds) {
			RolePermissionJpaEntity entity = new RolePermissionJpaEntity();
			entity.setId(idGenerator.nextId());
			entity.setRoleId(roleId);
			entity.setPermissionId(permissionId);
			entity.setDeleted(0L);
			inserts.add(entity);
		}
		if (!inserts.isEmpty()) {
			jpa.saveAllAndFlush(inserts);
		}
		return true;
	}

	@Override
	public void removeAllByRoleId(Long roleId) {
		jpa.softDeleteByRoleId(roleId);
	}

	@Override
	public long countByPermissionId(Long permissionId) {
		return jpa.countByPermissionIdAndDeleted(permissionId, 0L);
	}

}