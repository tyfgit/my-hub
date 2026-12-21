package com.myhub.api.system.auth.application;

import com.myhub.api.common.MaskingUtils;
import com.myhub.api.common.PageResult;
import com.myhub.api.common.SnowflakeIdGenerator;
import com.myhub.api.system.auth.domain.LoginLog;
import com.myhub.api.system.auth.domain.LoginLogRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * 登录 / 账号审计日志记录与查询（独立事务，失败路径抛异常时日志仍可落库）。
 */
@Service
public class LoginLogService {

	/** 审计日志视图（不暴露 domain 类型，供管理端查询）。 */
	public record LoginLogView(Long id, Long userId, String usernameMasked, String action, String loginType,
			String clientType, String ip, String ua, String result, String failureCode, String detail,
			LocalDateTime createdAt) {
	}

	/** 审计动作：管理端变更（用户/角色/权限/会话等），记录在 sys_login_log。 */
	public static final String ACTION_ADMIN_CHANGE = "ADMIN_CHANGE";

	/** 审计结果：成功。 */
	public static final String RESULT_SUCCESS = "SUCCESS";

	private final LoginLogRepository repository;

	private final SnowflakeIdGenerator idGenerator;

	private final Clock clock;

	public LoginLogService(LoginLogRepository repository, SnowflakeIdGenerator idGenerator, Clock clock) {
		this.repository = repository;
		this.idGenerator = idGenerator;
		this.clock = clock;
	}

	@Transactional
	public void record(Long userId, String usernameRaw, String action, String loginType, String clientType,
			String ip, String ua, String result, String failureCode, String detail) {
		String masked = usernameRaw == null ? "" : MaskingUtils.maskGeneric(usernameRaw.trim());
		repository.insert(new LoginLog(idGenerator.nextId(), userId, masked, action, loginType, clientType,
				truncate(ip, 45), truncate(ua, 512), result, failureCode, detail, LocalDateTime.now(clock)));
	}

	/**
	 * 记录管理端变更审计（targetType 取 USER / ROLE / PERMISSION / SESSION）。
	 */
	@Transactional
	public void recordAdminChange(Long targetUserId, String targetUsername, String targetType, String detail,
			String ip, String ua) {
		record(targetUserId, targetUsername, ACTION_ADMIN_CHANGE, targetType, "ADMIN", ip, ua, RESULT_SUCCESS, null,
				detail);
	}

	/**
	 * 管理端分页检索登录日志（时间倒序）。
	 */
	@Transactional(readOnly = true)
	public PageResult<LoginLogView> search(Long userId, String action, String result, String keyword, int page,
			int size) {
		int p = PageResult.normalizePage(page);
		int s = PageResult.normalizeSize(size);
		String actionFilter = blankToNull(action);
		String resultFilter = blankToNull(result);
		String kw = blankToNull(keyword);
		PageResult<LoginLog> found = repository.search(userId, actionFilter, resultFilter, kw, p, s);
		return PageResult.of(found.list().stream().map(LoginLogService::toView).toList(), found.total(), p, s);
	}

	private static LoginLogView toView(LoginLog l) {
		return new LoginLogView(l.id(), l.userId(), l.usernameMasked(), l.action(), l.loginType(), l.clientType(),
				l.ip(), l.ua(), l.result(), l.failureCode(), l.detail(), l.createdAt());
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

	private static String truncate(String v, int max) {
		if (v == null) {
			return null;
		}
		return v.length() <= max ? v : v.substring(0, max);
	}

}