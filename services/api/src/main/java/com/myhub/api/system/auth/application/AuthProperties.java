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

	private Verification verification = new Verification();

	private OAuth oauth = new OAuth();

	public Verification getVerification() {
		return verification;
	}

	public void setVerification(Verification verification) {
		this.verification = verification;
	}

	public OAuth getOauth() {
		return oauth;
	}

	public void setOauth(OAuth oauth) {
		this.oauth = oauth;
	}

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

	/**
	 * 验证码发送配置：mode=log（dev/测试，验证码写日志，生产环境禁止）/ live（SMTP 邮件 + 短信网关）。
	 */
	public static class Verification {

		private String mode = "log";

		private String mailFrom = "";

		private String smsGatewayUrl = "";

		private String smsGatewayToken = "";

		public String getMode() {
			return mode;
		}

		public void setMode(String mode) {
			this.mode = mode;
		}

		public String getMailFrom() {
			return mailFrom;
		}

		public void setMailFrom(String mailFrom) {
			this.mailFrom = mailFrom;
		}

		public String getSmsGatewayUrl() {
			return smsGatewayUrl;
		}

		public void setSmsGatewayUrl(String smsGatewayUrl) {
			this.smsGatewayUrl = smsGatewayUrl;
		}

		public String getSmsGatewayToken() {
			return smsGatewayToken;
		}

		public void setSmsGatewayToken(String smsGatewayToken) {
			this.smsGatewayToken = smsGatewayToken;
		}

		public boolean isLive() {
			return "live".equalsIgnoreCase(mode);
		}

	}

	/**
	 * 第三方 OAuth 配置：auto-create 控制首次登录是否自动建号；clients 按 provider（wechat/qq）配置凭据。
	 */
	public static class OAuth {

		private boolean autoCreate = true;

		private Map<String, Client> clients = new HashMap<>();

		public boolean isAutoCreate() {
			return autoCreate;
		}

		public void setAutoCreate(boolean autoCreate) {
			this.autoCreate = autoCreate;
		}

		public Map<String, Client> getClients() {
			return clients;
		}

		public void setClients(Map<String, Client> clients) {
			this.clients = clients;
		}

		public Client clientOf(String provider) {
			return clients.get(provider);
		}

	}

	public static class Client {

		private String appId = "";

		private String appSecret = "";

		private String redirectUri = "";

		public String getAppId() {
			return appId;
		}

		public void setAppId(String appId) {
			this.appId = appId;
		}

		public String getAppSecret() {
			return appSecret;
		}

		public void setAppSecret(String appSecret) {
			this.appSecret = appSecret;
		}

		public String getRedirectUri() {
			return redirectUri;
		}

		public void setRedirectUri(String redirectUri) {
			this.redirectUri = redirectUri;
		}

	}

}