package com.myhub.api.system.auth.application;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuthProviderGuardTest {

	@Test
	void disabledProvidersNeedNoConfiguration() {
		AuthProviderGuard guard = new AuthProviderGuard(new AuthProperties(), new MockEnvironment());
		assertThatCode(guard::validate).doesNotThrowAnyException();
	}

	@Test
	void enabledWechatWithoutCredentialsFailsFastWithEnvNames() {
		AuthProperties properties = new AuthProperties();
		AuthProperties.Provider wechat = new AuthProperties.Provider();
		wechat.setEnabled(true);
		properties.getProvider().put("wechat", wechat);
		AuthProviderGuard guard = new AuthProviderGuard(properties, new MockEnvironment());

		assertThatThrownBy(guard::validate).isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("HUB_WECHAT_APP_ID")
			.hasMessageContaining("HUB_WECHAT_APP_SECRET")
			.hasMessageContaining("HUB_WECHAT_REDIRECT_URI");
	}

	@Test
	void enabledEmailInLiveModeRequiresMailConfiguration() {
		AuthProperties properties = new AuthProperties();
		AuthProperties.Provider email = new AuthProperties.Provider();
		email.setEnabled(true);
		properties.getProvider().put("email-code", email);
		properties.getVerification().setMode("live");
		AuthProviderGuard guard = new AuthProviderGuard(properties, new MockEnvironment());

		assertThatThrownBy(guard::validate).isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("HUB_MAIL_HOST")
			.hasMessageContaining("HUB_MAIL_FROM");
	}

	@Test
	void prodRejectsLoggingVerificationSender() {
		AuthProperties properties = new AuthProperties();
		AuthProperties.Provider email = new AuthProperties.Provider();
		email.setEnabled(true);
		properties.getProvider().put("email-code", email);
		MockEnvironment env = new MockEnvironment();
		env.setActiveProfiles("prod");
		AuthProviderGuard guard = new AuthProviderGuard(properties, env);

		assertThatThrownBy(guard::validate).isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("HUB_AUTH_CODE_MODE=live");
	}

}