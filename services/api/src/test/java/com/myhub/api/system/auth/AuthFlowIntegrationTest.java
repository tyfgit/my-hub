package com.myhub.api.system.auth;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 账号认证闭环集成测试：真实 MySQL（Flyway 迁移） + Redis（Testcontainers）。
 * 本机无 Docker 时自动跳过（disabledWithoutDocker），不影响单元测试运行。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"hub.env.check-required=false", "hub.admin.username=admin", "hub.admin.password=Admin123456",
		"hub.auth.verification.mode=log" })
@Testcontainers(disabledWithoutDocker = true)
class AuthFlowIntegrationTest {

	@Container
	static final MySQLContainer MYSQL = new MySQLContainer(DockerImageName.parse("mysql:8.4"));

	@Container
	static final GenericContainer<?> REDIS = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
		.withExposedPorts(6379)
		.withCommand("redis-server", "--requirepass", "it-redis-pass");

	@DynamicPropertySource
	static void registerProperties(DynamicPropertyRegistry registry) {
		registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
		registry.add("spring.datasource.username", MYSQL::getUsername);
		registry.add("spring.datasource.password", MYSQL::getPassword);
		registry.add("spring.data.redis.host", REDIS::getHost);
		registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
		registry.add("spring.data.redis.password", () -> "it-redis-pass");
	}

	@LocalServerPort
	int port;

	@Autowired
	ObjectMapper objectMapper;

	private final HttpClient http = HttpClient.newHttpClient();

	private record Reply(int status, JsonNode body) {
		String code() {
			return body.path("code").asString();
		}

		JsonNode data() {
			return body.path("data");
		}
	}

	private Reply call(String method, String path, Object body, String bearer) throws Exception {
		HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
			.header("Content-Type", "application/json");
		if (bearer != null) {
			builder.header("Authorization", "Bearer " + bearer);
		}
		HttpRequest.BodyPublisher publisher = body == null
				? HttpRequest.BodyPublishers.noBody()
				: HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body));
		builder.method(method, publisher);
		HttpResponse<String> response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
		return new Reply(response.statusCode(), objectMapper.readTree(response.body()));
	}

	@Test
	void registerLoginRefreshLogoutFlow() throws Exception {
		String username = "it_flow_" + System.nanoTime() % 100000;
		String password = "Test12345b";

		// 注册即登录（201 Created）
		Reply registered = call("POST", "/api/v1/auth/register",
				Map.of("username", username, "password", password, "nickname", "集成测试"), null);
		assertThat(registered.status()).isEqualTo(201);
		assertThat(registered.code()).isEqualTo("0");
		String firstAccess = registered.data().path("tokens").path("accessToken").asString();
		assertThat(firstAccess).isNotBlank();

		// 用户名重复 → B0101
		Reply duplicate = call("POST", "/api/v1/auth/register",
				Map.of("username", username, "password", password), null);
		assertThat(duplicate.code()).isEqualTo("B0101");

		// 错误密码 → A0105
		Reply wrongPassword = call("POST", "/api/v1/auth/login/password",
				Map.of("username", username, "password", "WrongPass123", "clientType", "WEB"), null);
		assertThat(wrongPassword.code()).isEqualTo("A0105");

		// 正确密码登录 → 拿新会话
		Reply loggedIn = call("POST", "/api/v1/auth/login/password",
				Map.of("username", username, "password", password, "clientType", "WEB"), null);
		assertThat(loggedIn.code()).isEqualTo("0");
		String access = loggedIn.data().path("tokens").path("accessToken").asString();
		String refresh = loggedIn.data().path("tokens").path("refreshToken").asString();
		assertThat(access).isNotBlank();
		assertThat(refresh).isNotBlank();

		// /me 鉴权通过
		Reply me = call("GET", "/api/v1/me", null, access);
		assertThat(me.status()).isEqualTo(200);
		assertThat(me.code()).isEqualTo("0");
		assertThat(me.data().path("username").asString()).isEqualTo(username);

		// refresh 轮换：旧 refreshToken 复用应失败，旧 accessToken 随之失效
		Reply refreshed = call("POST", "/api/v1/auth/refresh", Map.of("refreshToken", refresh), null);
		assertThat(refreshed.code()).isEqualTo("0");
		String rotatedAccess = refreshed.data().path("tokens").path("accessToken").asString();
		String rotatedRefresh = refreshed.data().path("tokens").path("refreshToken").asString();
		assertThat(rotatedAccess).isNotBlank();
		assertThat(rotatedRefresh).isNotBlank();
		assertThat(call("GET", "/api/v1/me", null, access).code()).isEqualTo("A0201");
		Reply reused = call("POST", "/api/v1/auth/refresh", Map.of("refreshToken", refresh), null);
		assertThat(reused.code()).isNotEqualTo("0");

		// 登出后新 accessToken 失效
		Reply logout = call("POST", "/api/v1/auth/logout", null, rotatedAccess);
		assertThat(logout.code()).isEqualTo("0");
		Reply afterLogout = call("GET", "/api/v1/me", null, rotatedAccess);
		assertThat(afterLogout.status()).isEqualTo(401);
		assertThat(afterLogout.code()).isEqualTo("A0201");
	}

	@Test
	void providersDefaultOnlyPasswordEnabled() throws Exception {
		Reply providers = call("GET", "/api/v1/auth/providers", null, null);
		assertThat(providers.code()).isEqualTo("0");
		Map<String, Boolean> enabled = new java.util.HashMap<>();
		for (JsonNode provider : providers.data().path("providers")) {
			enabled.put(provider.path("code").asString(), provider.path("enabled").asBoolean());
		}
		assertThat(enabled).containsEntry("password", true)
			.containsEntry("email-code", false)
			.containsEntry("sms-code", false)
			.containsEntry("wechat", false)
			.containsEntry("qq", false);
	}

	@Test
	void disabledVerificationChannelIsRejected() throws Exception {
		Reply send = call("POST", "/api/v1/auth/code/send",
				Map.of("channel", "email", "target", "disabled@example.com", "scene", "login"), null);
		assertThat(send.code()).isEqualTo("A0104");
	}

	@Test
	void unauthenticatedMeIsRejected() throws Exception {
		Reply me = call("GET", "/api/v1/me", null, null);
		assertThat(me.status()).isEqualTo(401);
		assertThat(me.code()).isEqualTo("A0201");
	}

}