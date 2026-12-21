package com.myhub.api.system.auth.application;

import com.myhub.api.common.MaskingUtils;
import com.myhub.api.common.SnowflakeIdGenerator;
import com.myhub.api.system.auth.domain.LoginLog;
import com.myhub.api.system.auth.domain.LoginLogRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * 登录审计日志记录（独立事务，失败路径抛异常时日志仍可落库）。
 */
@Service
public class LoginLogService {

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

	private static String truncate(String v, int max) {
		if (v == null) {
			return null;
		}
		return v.length() <= max ? v : v.substring(0, max);
	}

}