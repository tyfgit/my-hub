package com.myhub.api.system.auth.infrastructure.security;

import com.myhub.api.common.ErrorCode;
import com.myhub.api.common.Result;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 认证安全链（Bearer 会话 + 默认拒绝）：匿名白名单仅限登录/注册/刷新/生存探测/OpenAPI 文档，其余端点必须认证。
 * 401 / 403 统一输出 Result JSON。
 */
@Configuration
@EnableWebSecurity
public class AuthSecurityConfig {

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, BearerTokenFilter bearerTokenFilter,
			JsonMapper jsonMapper) throws Exception {
		http.csrf(AbstractHttpConfigurer::disable)
			.cors(Customizer.withDefaults())
			.httpBasic(AbstractHttpConfigurer::disable)
			.formLogin(AbstractHttpConfigurer::disable)
			.logout(AbstractHttpConfigurer::disable)
			.sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(auth -> auth
				.requestMatchers("/api/ping", "/actuator/health", "/actuator/health/**", "/v3/api-docs/**",
						"/swagger-ui.html", "/swagger-ui/**")
				.permitAll()
				.requestMatchers(HttpMethod.GET, "/api/v1/auth/providers")
				.permitAll()
				.requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login/password",
						"/api/v1/auth/refresh", "/api/v1/auth/code/send", "/api/v1/auth/login/code",
						"/api/v1/auth/login/oauth/*")
				.permitAll()
				.requestMatchers(HttpMethod.GET, "/api/v1/auth/oauth/*/authorize-url")
				.permitAll()
				.anyRequest()
				.authenticated())
			.exceptionHandling(ex -> ex
				.authenticationEntryPoint((request, response, authException) -> writeJson(response, jsonMapper,
						ErrorCode.UNAUTHENTICATED.httpStatus(), Result.fail(ErrorCode.UNAUTHENTICATED, "未登录或登录已失效")))
				.accessDeniedHandler((request, response, accessDeniedException) -> writeJson(response, jsonMapper,
						ErrorCode.FORBIDDEN.httpStatus(), Result.fail(ErrorCode.FORBIDDEN))))
			.addFilterBefore(bearerTokenFilter, UsernamePasswordAuthenticationFilter.class);
		return http.build();
	}

	private static void writeJson(HttpServletResponse response, JsonMapper jsonMapper, int status, Result<Void> body)
			throws IOException {
		response.setStatus(status);
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.getWriter().write(jsonMapper.writeValueAsString(body));
	}

}