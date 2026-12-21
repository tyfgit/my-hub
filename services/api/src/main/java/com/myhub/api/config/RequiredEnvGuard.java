package com.myhub.api.config;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import java.util.List;

/**
 * 必需环境变量守卫：在 DataSource 等 Bean 实例化之前检查，缺失时立即报「请设置环境变量 XXX」，不打印任何值。
 * 测试可通过 hub.env.check-required=false 关闭（例如使用 Testcontainers 动态属性）。
 */
@Configuration
public class RequiredEnvGuard {

	/** P0 必需变量：MySQL、Redis 与初始管理员（其余扩展 Provider 变量仅在启用时校验）。 */
	private static final List<String> REQUIRED_ENV = List.of("MY_HUB_DB_USER", "MY_HUB_DB_PASSWORD",
			"MY_HUB_REDIS_PASSWORD", "HUB_ADMIN_USERNAME", "HUB_ADMIN_PASSWORD");

	@Bean
	static BeanFactoryPostProcessor requiredEnvPostProcessor(Environment env) {
		return beanFactory -> {
			if (!Boolean.parseBoolean(env.getProperty("hub.env.check-required", "true"))) {
				return;
			}
			for (String name : REQUIRED_ENV) {
				String value = env.getProperty(name);
				if (value == null || value.isBlank()) {
					throw new IllegalStateException("请设置环境变量 " + name);
				}
			}
		};
	}

}