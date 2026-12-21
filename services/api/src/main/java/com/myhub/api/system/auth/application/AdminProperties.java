package com.myhub.api.system.auth.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 初始超级管理员配置（hub.admin.*），来自环境变量 HUB_ADMIN_USERNAME / HUB_ADMIN_PASSWORD。
 */
@ConfigurationProperties(prefix = "hub.admin")
public class AdminProperties {

	private String username = "";

	private String password = "";

	public String getUsername() {
		return username;
	}

	public void setUsername(String username) {
		this.username = username;
	}

	public String getPassword() {
		return password;
	}

	public void setPassword(String password) {
		this.password = password;
	}

}