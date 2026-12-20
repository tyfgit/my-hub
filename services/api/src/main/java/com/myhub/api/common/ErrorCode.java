package com.myhub.api.common;

/**
 * 全局错误码。分段：A0xxx 认证、A03xx 权限、B0xxx 业务、C0xxx 系统依赖。
 * HTTP 状态码表达类别，业务细节在 code。
 */
public enum ErrorCode {

	// ---- 认证 A0xxx ----
	VERIFICATION_CODE_WRONG("A0101", 400, "验证码错误"),
	VERIFICATION_CODE_EXPIRED("A0102", 400, "验证码已过期，请重新获取"),
	RATE_LIMITED("A0103", 429, "操作过于频繁，请稍后再试"),
	PROVIDER_DISABLED("A0104", 400, "登录方式未启用"),
	BAD_CREDENTIALS("A0105", 401, "用户名或密码错误"),
	ACCOUNT_LOCKED("A0106", 429, "失败次数过多，请稍后再试"),
	WEAK_PASSWORD("A0107", 400, "密码强度不足"),
	REGISTER_DISABLED("A0108", 403, "当前未开放注册"),
	ACCOUNT_DISABLED("A0109", 403, "账号已被禁用"),
	UNAUTHENTICATED("A0201", 401, "登录已失效，请重新登录"),
	REFRESH_TOKEN_INVALID("A0202", 401, "登录已过期，请重新登录"),

	// ---- 权限 A03xx ----
	FORBIDDEN("A0301", 403, "无权限执行该操作"),

	// ---- 业务 B0xxx ----
	BAD_REQUEST("B0400", 400, "请求参数错误"),
	USERNAME_TAKEN("B0101", 409, "用户名已被占用"),
	IDENTITY_TAKEN("B0102", 409, "该登录方式已被其他账号绑定"),
	LAST_IDENTITY("B0103", 422, "至少保留一种登录方式"),
	IDENTITY_NOT_FOUND("B0104", 404, "绑定关系不存在"),
	ROLE_CODE_TAKEN("B0105", 409, "角色编码已存在"),
	PERMISSION_CODE_TAKEN("B0106", 409, "权限码已存在"),
	BUILTIN_ROLE("B0107", 422, "内置角色不可修改或删除"),
	ROLE_IN_USE("B0108", 409, "角色正在使用中，无法删除"),
	PERMISSION_IN_USE("B0109", 409, "权限被引用或存在子节点，无法删除"),
	NOT_FOUND("B0404", 404, "资源不存在"),
	ROLE_NOT_FOUND("B0410", 404, "角色不存在"),
	PERMISSION_NOT_FOUND("B0411", 404, "权限不存在"),
	PARENT_PERMISSION_INVALID("B0412", 422, "父级权限无效"),
	ROLE_DISABLED("B0413", 422, "角色已禁用"),
	USER_NOT_FOUND("B0414", 404, "用户不存在"),
	ADMIN_SEED_INVALID("B0415", 422, "初始管理员配置不合法"),

	// ---- 系统依赖 C0xxx ----
	INTERNAL_ERROR("C0500", 500, "服务暂时不可用，请稍后重试");

	private final String code;
	private final int httpStatus;
	private final String defaultMessage;

	ErrorCode(String code, int httpStatus, String defaultMessage) {
		this.code = code;
		this.httpStatus = httpStatus;
		this.defaultMessage = defaultMessage;
	}

	public String code() {
		return code;
	}

	public int httpStatus() {
		return httpStatus;
	}

	public String defaultMessage() {
		return defaultMessage;
	}

}