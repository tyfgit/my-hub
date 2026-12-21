package com.myhub.api.system.auth.infrastructure.persistence;

import com.myhub.api.common.PageResult;
import com.myhub.api.system.auth.domain.LoginLog;
import com.myhub.api.system.auth.domain.LoginLogRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

/**
 * LoginLogRepository 的 JPA 实现。
 */
@Repository
public class LoginLogRepositoryImpl implements LoginLogRepository {

	private final LoginLogJpaRepository jpa;

	public LoginLogRepositoryImpl(LoginLogJpaRepository jpa) {
		this.jpa = jpa;
	}

	@Override
	public void insert(LoginLog log) {
		LoginLogJpaEntity e = new LoginLogJpaEntity();
		e.setId(log.id());
		e.setUserId(log.userId());
		e.setUsernameMasked(log.usernameMasked() == null ? "" : log.usernameMasked());
		e.setAction(log.action());
		e.setLoginType(log.loginType());
		e.setClientType(log.clientType());
		e.setIp(log.ip());
		e.setUa(truncate(log.ua(), 512));
		e.setResult(log.result());
		e.setFailureCode(log.failureCode());
		e.setDetail(truncate(log.detail(), 255));
		e.setDeleted((byte) 0);
		jpa.saveAndFlush(e);
	}

	@Override
	public java.util.Optional<LoginLog> findById(Long id) {
		return jpa.findById(id).map(this::toDomain);
	}

	public PageResult<LoginLog> search(Long userId, String action, String result, String keyword, int page, int size) {
		PageRequest pageable = PageRequest.of(Math.max(0, page - 1), size, Sort.by(Sort.Direction.DESC, "createdAt")
			.and(Sort.by(Sort.Direction.DESC, "id")));
		String kw = keyword == null || keyword.isBlank() ? null : keyword.trim();
		Page<LoginLogJpaEntity> resultPage = jpa.search(userId, emptyToNull(action), emptyToNull(result), kw, pageable);
		return PageResult.of(resultPage.getContent().stream().map(this::toDomain).toList(),
				resultPage.getTotalElements(), page, size);
	}

	private static String emptyToNull(String v) {
		return v == null || v.isBlank() ? null : v;
	}

	private static String truncate(String v, int max) {
		if (v == null) {
			return null;
		}
		return v.length() <= max ? v : v.substring(0, max);
	}

	private LoginLog toDomain(LoginLogJpaEntity e) {
		return new LoginLog(e.getId(), e.getUserId(), e.getUsernameMasked(), e.getAction(), e.getLoginType(),
				e.getClientType(), e.getIp(), e.getUa(), e.getResult(), e.getFailureCode(), e.getDetail(),
				e.getCreatedAt());
	}

}