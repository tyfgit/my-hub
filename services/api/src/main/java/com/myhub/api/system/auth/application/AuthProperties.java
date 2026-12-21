package com.myhub.api.system.auth.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * 认证配置（hub.auth.*）：注册开关、令牌 TTL、各登录 Provider 开关（默认仅 password 开启）。
 */
@ConfigurationProperties(prefix = "hub.auth")
public class AuthProperties {

	private boolean registerEnabled = true;

	private Duration accessTokenTtl = Duration.ofHours(2);

	private Duration refreshTokenTtl = Duration.ofDays(30);

	private Map<String, Provider> provider = new HashMap<>();

	public boolean isRegisterEnabled() {
		return registerEnabled;
	}

	public void setRegisterEnabled(boolean registerEnabled) {
		this.registerEnabled = registerEnabled;
	}

	public Duration getAccessTokenTtl() {
		return accessTokenTtl;
	}

	public void setAccessTokenTtl(Duration accessTokenTtl) {
		this.accessTokenTtl = accessTokenTtl;
	}

	public Duration getRefreshTokenTtl() {
		return refreshTokenTtl;
	}

	public void setRefreshTokenTtl(Duration refreshTokenTtl) {
		this.refreshTokenTtl = refreshTokenTtl;
	}

	public Map<String, Provider> getProvider() {
		return provider;
	}

	public void setProvider(Map<String, Provider> provider) {
		this.provider = provider;
	}

	/** 某个 Provider 是否启用；password 未配置时默认启用，其余默认关闭。 */
	public boolean isProviderEnabled(String code) {
		Provider p = provider.get(code);
		if (p == null) {
			return "password".equals(code);
		}
		return p.isEnabled();
	}

	public static class Provider {

		private boolean enabled;

		public boolean isEnabled() {
			return enabled;
		}

		public void setEnabled(boolean enabled) {
			this.enabled = enabled;
		}

	}

}