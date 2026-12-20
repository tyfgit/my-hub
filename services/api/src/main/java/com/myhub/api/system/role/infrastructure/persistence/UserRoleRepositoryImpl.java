package com.myhub.api.system.role.infrastructure.persistence;

import com.myhub.api.common.SnowflakeIdGenerator;
import com.myhub.api.system.role.domain.UserRoleRepository;

import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * UserRoleRepository 的 JPA 实现。
 */
@Repository
public class UserRoleRepositoryImpl implements UserRoleRepository {

	private final UserRoleJpaRepository jpa;

	private final SnowflakeIdGenerator idGenerator;

	public UserRoleRepositoryImpl(UserRoleJpaRepository jpa, SnowflakeIdGenerator idGenerator) {
		this.jpa = jpa;
		this.idGenerator = idGenerator;
	}

	@Override
	public List<Long> findRoleIdsByUserId(Long userId) {
		return jpa.findByUserIdAndDeleted(userId, 0L).stream().map(UserRoleJpaEntity::getRoleId).toList();
	}

	@Override
	public List<Long> findUserIdsByRoleId(Long roleId) {
		return jpa.findByRoleIdAndDeleted(roleId, 0L).stream().map(UserRoleJpaEntity::getUserId).toList();
	}

	@Override
	public long countByRoleId(Long roleId) {
		return jpa.countByRoleIdAndDeleted(roleId, 0L);
	}

	@Override
	public boolean replaceUserRoles(Long userId, Collection<Long> roleIds) {
		Set<Long> target = new LinkedHashSet<>(roleIds);
		List<UserRoleJpaEntity> current = jpa.findByUserIdAndDeleted(userId, 0L);
		Set<Long> currentRoleIds = current.stream().map(UserRoleJpaEntity::getRoleId).collect(Collectors.toSet());

		List<Long> toRemoveIds = current.stream()
			.filter(e -> !target.contains(e.getRoleId()))
			.map(UserRoleJpaEntity::getId)
			.toList();
		List<Long> toAddRoleIds = target.stream().filter(id -> !currentRoleIds.contains(id)).toList();
		if (toRemoveIds.isEmpty() && toAddRoleIds.isEmpty()) {
			return false;
		}
		if (!toRemoveIds.isEmpty()) {
			jpa.softDeleteByIds(toRemoveIds);
		}
		List<UserRoleJpaEntity> inserts = new ArrayList<>();
		for (Long roleId : toAddRoleIds) {
			UserRoleJpaEntity entity = new UserRoleJpaEntity();
			entity.setId(idGenerator.nextId());
			entity.setUserId(userId);
			entity.setRoleId(roleId);
			entity.setDeleted(0L);
			inserts.add(entity);
		}
		if (!inserts.isEmpty()) {
			jpa.saveAllAndFlush(inserts);
		}
		return true;
	}

	@Override
	public void removeAllByUserId(Long userId) {
		jpa.softDeleteByUserId(userId);
	}

	@Override
	public void removeAllByRoleId(Long roleId) {
		jpa.softDeleteByRoleId(roleId);
	}

}