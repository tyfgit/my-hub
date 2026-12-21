package com.myhub.api.system.admin.api;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 管理端控制器公共请求信息提取（IP / User-Agent）。
 */
final class WebRequests {

	private WebRequests() {
	}

	static String clientIp(HttpServletRequest request) {
		String forwarded = request.getHeader("X-Forwarded-For");
		String ip = forwarded != null && !forwarded.isBlank() ? forwarded.split(",")[0].trim()
				: request.getRemoteAddr();
		return ip == null ? "unknown" : (ip.length() > 45 ? ip.substring(0, 45) : ip);
	}

	static String userAgent(HttpServletRequest request) {
		String ua = request.getHeader("User-Agent");
		return ua == null ? "" : (ua.length() > 512 ? ua.substring(0, 512) : ua);
	}

}