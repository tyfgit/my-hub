package com.myhub.api.system.permission.infrastructure.persistence;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.system.permission.domain.Permission;
import com.myhub.api.system.permission.domain.PermissionRepository;
import com.myhub.api.system.permission.domain.PermissionType;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * PermissionRepository 的 JPA 实现。
 */
@Repository
public class PermissionRepositoryImpl implements PermissionRepository {

	private final PermissionJpaRepository jpa;

	private final Clock clock;

	public PermissionRepositoryImpl(PermissionJpaRepository jpa, Clock clock) {
		this.jpa = jpa;
		this.clock = clock;
	}

	@Override
	public Optional<Permission> findById(Long id) {
		return jpa.findByIdAndDeleted(id, 0L).map(PermissionRepositoryImpl::toDomain);
	}

	@Override
	public Optional<Permission> findByCode(String code) {
		return jpa.findByCodeAndDeleted(code, 0L).map(PermissionRepositoryImpl::toDomain);
	}

	@Override
	public List<Permission> findByIds(Collection<Long> ids) {
		if (ids == null || ids.isEmpty()) {
			return List.of();
		}
		return jpa.findByIdInAndDeleted(ids, 0L).stream().map(PermissionRepositoryImpl::toDomain).toList();
	}

	@Override
	public List<Permission> findAllOrdered() {
		return jpa.findByDeletedOrderByParentIdAscSortAscIdAsc(0L).stream().map(PermissionRepositoryImpl::toDomain).toList();
	}

	@PersistenceContext
	private EntityManager entityManager;

	@Override
	public Permission insert(Permission permission) {
		PermissionJpaEntity entity = new PermissionJpaEntity();
		entity.setId(permission.id());
		entity.setParentId(permission.parentId());
		entity.setType(permission.type().name());
		entity.setCode(permission.code());
		entity.setName(permission.name());
		entity.setPath(permission.path());
		entity.setComponent(permission.component());
		entity.setIcon(permission.icon());
		entity.setSort(permission.sort());
		entity.setStatus((byte) (permission.enabled() ? 0 : 1));
		entity.setDeleted(0L);
		entityManager.persist(entity);
		entityManager.flush();
		return toDomain(entity);
	}

	@Override
	public void update(Long id, Long parentId, PermissionType type, String code, String name, String path,
			String component, String icon, int sort, boolean enabled) {
		PermissionJpaEntity entity = jpa.findByIdAndDeleted(id, 0L)
			.orElseThrow(() -> new BusinessException(ErrorCode.PERMISSION_NOT_FOUND));
		entity.setParentId(parentId);
		entity.setType(type.name());
		entity.setCode(code);
		entity.setName(name);
		entity.setPath(path);
		entity.setComponent(component);
		entity.setIcon(icon);
		entity.setSort(sort);
		entity.setStatus((byte) (enabled ? 0 : 1));
	}

	@Override
	public void softDelete(Long id) {
		jpa.findByIdAndDeleted(id, 0L).orElseThrow(() -> new BusinessException(ErrorCode.PERMISSION_NOT_FOUND));
		jpa.softDeleteById(id, LocalDateTime.now(clock));
	}

	@Override
	public boolean existsChild(Long parentId) {
		return jpa.existsByParentIdAndDeleted(parentId, 0L);
	}

	private static Permission toDomain(PermissionJpaEntity e) {
		return new Permission(e.getId(), e.getParentId(), PermissionType.fromCode(e.getType()), e.getCode(),
				e.getName(), e.getPath(), e.getComponent(), e.getIcon(), e.getSort() == null ? 0 : e.getSort(),
				e.getStatus() != null && e.getStatus() == 0, e.getCreatedAt());
	}

}