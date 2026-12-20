package com.myhub.api.system.auth.domain;

/**
 * 客户端类型：同一用户同一端只保留最新会话（新登录踢旧会话），不同端互不影响。
 */
public enum ClientType {

	ADMIN, WEB, MOBILE;

	public static ClientType fromCode(String code) {
		if (code == null) {
			throw new IllegalArgumentException("clientType is required");
		}
		try {
			return ClientType.valueOf(code.trim().toUpperCase());
		}
		catch (IllegalArgumentException ex) {
			throw new IllegalArgumentException("unknown clientType: " + code);
		}
	}

}