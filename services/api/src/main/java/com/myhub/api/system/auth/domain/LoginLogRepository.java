package com.myhub.api.system.auth.domain;

import com.myhub.api.common.PageResult;

import java.util.Optional;

/**
 * 登录审计日志仓储。
 */
public interface LoginLogRepository {

	void insert(LoginLog log);

	Optional<LoginLog> findById(Long id);

	PageResult<LoginLog> search(Long userId, String action, String result, String keyword, int page, int size);

}