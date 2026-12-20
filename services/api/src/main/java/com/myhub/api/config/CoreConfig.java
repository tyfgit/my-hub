package com.myhub.api.config;

import com.myhub.api.common.SnowflakeIdGenerator;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.ZoneId;

/**
 * 纯技术配置：时钟、雪花 ID、密码哈希器（Argon2id）。不含业务逻辑。
 */
@Configuration
public class CoreConfig {

	public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

	@Bean
	Clock clock() {
		return Clock.system(ZONE);
	}

	@Bean
	SnowflakeIdGenerator snowflakeIdGenerator(@Value("${hub.id.worker-id:0}") long workerId) {
		return new SnowflakeIdGenerator(workerId);
	}

	/**
	 * Argon2id：memory 16MB / iterations 2 / parallelism 1 / salt 16 / hash 32（Spring Security 5.8 默认参数）。
	 */
	@Bean
	PasswordEncoder passwordEncoder() {
		return Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
	}

}