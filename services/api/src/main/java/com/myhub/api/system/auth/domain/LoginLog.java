package com.myhub.api.system.auth.domain;

import java.time.LocalDateTime;

/**
 * 登录 / 账号审计日志（sys_login_log）。
 */
public record LoginLog(Long id, Long userId, String usernameMasked, String action, String loginType,
		String clientType, String ip, String ua, String result, String failureCode, String detail,
		LocalDateTime createdAt) {

	public static final String ACTION_LOGIN = "LOGIN";

	public static final String ACTION_LOGOUT = "LOGOUT";

	public static final String ACTION_REGISTER = "REGISTER";

	public static final String ACTION_REFRESH = "REFRESH";

	public static final String ACTION_CHANGE_PASSWORD = "CHANGE_PASSWORD";

	public static final String ACTION_BIND = "BIND";

	public static final String ACTION_UNBIND = "UNBIND";

	public static final String ACTION_ADMIN_CHANGE = "ADMIN_CHANGE";

	public static final String RESULT_SUCCESS = "SUCCESS";

	public static final String RESULT_FAILURE = "FAILURE";

}