package com.myhub.api.system.role.infrastructure.persistence;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.common.PageResult;
import com.myhub.api.system.role.domain.Role;
import com.myhub.api.system.role.domain.RoleRepository;
import com.myhub.api.system.role.domain.RoleStatus;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * RoleRepository 的 JPA 实现。
 */
@Repository
public class RoleRepositoryImpl implements RoleRepository {

	private final RoleJpaRepository jpa;

	private final Clock clock;

	public RoleRepositoryImpl(RoleJpaRepository jpa, Clock clock) {
		this.jpa = jpa;
		this.clock = clock;
	}

	@Override
	public Optional<Role> findById(Long id) {
		return jpa.findByIdAndDeleted(id, 0L).map(RoleRepositoryImpl::toDomain);
	}

	@Override
	public List<Role> findByIds(Collection<Long> ids) {
		if (ids == null || ids.isEmpty()) {
			return List.of();
		}
		return jpa.findByIdInAndDeleted(ids, 0L).stream().map(RoleRepositoryImpl::toDomain).toList();
	}

	@Override
	public Optional<Role> findByCode(String code) {
		return jpa.findByCodeAndDeleted(code, 0L).map(RoleRepositoryImpl::toDomain);
	}

	@PersistenceContext
	private EntityManager entityManager;

	@Override
	public Role insert(Role role) {
		RoleJpaEntity entity = new RoleJpaEntity();
		entity.setId(role.id());
		entity.setCode(role.code());
		entity.setName(role.name());
		entity.setDataScope((byte) role.dataScope());
		entity.setBuiltin((byte) (role.builtin() ? 1 : 0));
		entity.setStatus((byte) role.status().code());
		entity.setRemark(role.remark());
		entity.setDeleted(0L);
		entityManager.persist(entity);
		entityManager.flush();
		return toDomain(entity);
	}

	@Override
	public void update(Long id, String name, int dataScope, RoleStatus status, String remark) {
		RoleJpaEntity entity = load(id);
		entity.setName(name);
		entity.setDataScope((byte) dataScope);
		entity.setStatus((byte) status.code());
		entity.setRemark(remark);
	}

	@Override
	public void softDelete(Long id) {
		load(id);
		jpa.softDeleteById(id, LocalDateTime.now(clock));
	}

	@Override
	public List<Role> findAllOrdered() {
		return jpa.findByDeletedOrderByCreatedAtAscIdAsc(0L).stream().map(RoleRepositoryImpl::toDomain).toList();
	}

	@Override
	public PageResult<Role> search(String keyword, RoleStatus status, int page, int size) {
		int p = PageResult.normalizePage(page);
		int s = PageResult.normalizeSize(size);
		String kw = keyword == null ? "" : keyword.trim();
		String kwPrefix = kw.isEmpty() ? null : escapeLike(kw) + "%";
		Byte statusCode = status == null ? null : (byte) status.code();
		Page<RoleJpaEntity> result = jpa.search(statusCode, kwPrefix, PageRequest.of(p - 1, s));
		return PageResult.of(result.getContent().stream().map(RoleRepositoryImpl::toDomain).toList(),
				result.getTotalElements(), p, s);
	}

	private RoleJpaEntity load(Long id) {
		return jpa.findByIdAndDeleted(id, 0L).orElseThrow(() -> new BusinessException(ErrorCode.ROLE_NOT_FOUND));
	}

	private static Role toDomain(RoleJpaEntity e) {
		return new Role(e.getId(), e.getCode(), e.getName(), e.getDataScope(), e.getBuiltin() != null && e.getBuiltin() == 1,
				RoleStatus.fromCode(e.getStatus()), e.getRemark(), e.getCreatedAt());
	}

	private static String escapeLike(String value) {
		return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}

}