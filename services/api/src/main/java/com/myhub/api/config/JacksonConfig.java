package com.myhub.api.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * Jackson 全局配置：雪花 ID（Long）统一序列化为字符串，避免超出 JS Number.MAX_SAFE_INTEGER。
 */
@Configuration
public class JacksonConfig {

	@Bean
	JsonMapperBuilderCustomizer longAsStringCustomizer() {
		return builder -> {
			SimpleModule module = new SimpleModule("myhub-long-as-string");
			module.addSerializer(Long.class, ToStringSerializer.instance);
			module.addSerializer(Long.TYPE, ToStringSerializer.instance);
			builder.addModule(module);
		};
	}

}