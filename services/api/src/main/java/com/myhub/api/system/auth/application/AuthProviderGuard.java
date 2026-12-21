package com.myhub.api.system.auth.application;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;

import java.util.ArrayList;
import java.util.List;

/**
 * 启动时校验扩展登录渠道配置：未启用的 Provider 不校验任何凭据；启用但缺少必填环境变量则 fail-fast 并提示变量名。
 * 同时禁止生产 profile 使用 logging 验证码发送器。
 */
@Component
public class AuthProviderGuard {

	private final AuthProperties properties;

	private final Environment environment;

	public AuthProviderGuard(AuthProperties properties, Environment environment) {
		this.properties = properties;
		this.environment = environment;
	}

	@PostConstruct
	public void validate() {
		List<String> missing = new ArrayList<>();
		boolean emailEnabled = properties.isProviderEnabled("email-code");
		boolean smsEnabled = properties.isProviderEnabled("sms-code");
		boolean wechatEnabled = properties.isProviderEnabled("wechat");
		boolean qqEnabled = properties.isProviderEnabled("qq");
		boolean live = properties.getVerification().isLive();
		boolean prod = isProd();

		if ((emailEnabled || smsEnabled) && !live && prod) {
			throw new IllegalStateException("生产环境禁止使用 logging 验证码发送器，请设置环境变量 HUB_AUTH_CODE_MODE=live");
		}
		if (emailEnabled && live) {
			require(missing, "HUB_MAIL_HOST", environment.getProperty("spring.mail.host"));
			require(missing, "HUB_MAIL_USERNAME", environment.getProperty("spring.mail.username"));
			require(missing, "HUB_MAIL_PASSWORD", environment.getProperty("spring.mail.password"));
			require(missing, "HUB_MAIL_FROM", properties.getVerification().getMailFrom());
		}
		if (smsEnabled && live) {
			require(missing, "HUB_SMS_GATEWAY_URL", properties.getVerification().getSmsGatewayUrl());
			require(missing, "HUB_SMS_GATEWAY_TOKEN", properties.getVerification().getSmsGatewayToken());
		}
		if (wechatEnabled) {
			AuthProperties.Client client = properties.getOauth().clientOf("wechat");
			require(missing, "HUB_WECHAT_APP_ID", client == null ? null : client.getAppId());
			require(missing, "HUB_WECHAT_APP_SECRET", client == null ? null : client.getAppSecret());
			require(missing, "HUB_WECHAT_REDIRECT_URI", client == null ? null : client.getRedirectUri());
		}
		if (qqEnabled) {
			AuthProperties.Client client = properties.getOauth().clientOf("qq");
			require(missing, "HUB_QQ_APP_ID", client == null ? null : client.getAppId());
			require(missing, "HUB_QQ_APP_SECRET", client == null ? null : client.getAppSecret());
			require(missing, "HUB_QQ_REDIRECT_URI", client == null ? null : client.getRedirectUri());
		}
		if (!missing.isEmpty()) {
			throw new IllegalStateException("启用的登录渠道缺少必要配置，请设置环境变量 " + String.join(" / ", missing));
		}
	}

	private boolean isProd() {
		for (String profile : environment.getActiveProfiles()) {
			if ("prod".equalsIgnoreCase(profile)) {
				return true;
			}
		}
		return false;
	}

	private static void require(List<String> missing, String name, String value) {
		if (value == null || value.isBlank()) {
			missing.add(name);
		}
	}

}