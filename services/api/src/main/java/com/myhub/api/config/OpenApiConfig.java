package com.myhub.api.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 文档元信息（契约唯一来源；仅注册 Bearer 方案，不设全局 security，匿名接口不误导）。
 */
@Configuration
public class OpenApiConfig {

	@Bean
	OpenAPI myHubOpenApi() {
		return new OpenAPI()
			.info(new Info().title("my-hub API").version("v1").description("my-hub 后端接口契约"))
			.components(new Components().addSecuritySchemes("bearerAuth",
					new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("opaque")));
	}

}