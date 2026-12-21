package com.myhub.api.system.auth.api;

import com.myhub.api.common.Result;
import com.myhub.api.system.auth.api.dto.AuthResponse;
import com.myhub.api.system.auth.api.dto.LoginByPasswordRequest;
import com.myhub.api.system.auth.api.dto.ProvidersResponse;
import com.myhub.api.system.auth.api.dto.RefreshRequest;
import com.myhub.api.system.auth.api.dto.RegisterRequest;
import com.myhub.api.system.auth.application.AuthAppService;
import com.myhub.api.system.auth.application.SessionAuthenticator;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口（/api/v1/auth）：登录方式清单、账号密码注册 / 登录、刷新、登出。
 */
@Tag(name = "认证", description = "注册、登录、刷新、登出")
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

	private final AuthAppService authAppService;

	public AuthController(AuthAppService authAppService) {
		this.authAppService = authAppService;
	}

	@Operation(summary = "获取登录方式清单", description = "返回已启用的登录方式与注册开关，登录页据此动态渲染入口")
	@GetMapping("/providers")
	public Result<ProvidersResponse> providers() {
		return Result.ok(AuthMapper.toProvidersResponse(authAppService.providers()));
	}

	@Operation(summary = "账号密码注册", description = "用户名 4–32 位、密码 8–64 位；注册成功即签发会话令牌")
	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	public Result<AuthResponse> register(@Valid @RequestBody RegisterRequest request, HttpServletRequest servletRequest) {
		AuthAppService.AuthResult result = authAppService.register(
				new AuthAppService.RegisterCommand(request.username(), request.password(), request.nickname()),
				clientIp(servletRequest), userAgent(servletRequest));
		return Result.ok(AuthMapper.toAuthResponse(result));
	}

	@Operation(summary = "账号密码登录", description = "成功返回 access/refresh 令牌与用户信息；连续失败 5 次锁定 15 分钟")
	@PostMapping("/login/password")
	public Result<AuthResponse> loginByPassword(@Valid @RequestBody LoginByPasswordRequest request,
			HttpServletRequest servletRequest) {
		AuthAppService.AuthResult result = authAppService.login(
				new AuthAppService.LoginCommand(request.username(), request.password(), request.clientType()),
				clientIp(servletRequest), userAgent(servletRequest));
		return Result.ok(AuthMapper.toAuthResponse(result));
	}

	@Operation(summary = "刷新令牌", description = "一次性轮换：旧 refresh 失效，重放将吊销整族令牌")
	@PostMapping("/refresh")
	public Result<AuthResponse> refresh(@Valid @RequestBody RefreshRequest request, HttpServletRequest servletRequest) {
		AuthAppService.AuthResult result = authAppService.refresh(request.refreshToken(), clientIp(servletRequest),
				userAgent(servletRequest));
		return Result.ok(AuthMapper.toAuthResponse(result));
	}

	@Operation(summary = "退出登录", description = "删除当前会话并吊销当前端刷新令牌", security = @SecurityRequirement(name = "bearerAuth"))
	@PostMapping("/logout")
	public Result<Void> logout(@AuthenticationPrincipal SessionAuthenticator.AuthenticatedUser current,
			HttpServletRequest servletRequest) {
		authAppService.logout(current, clientIp(servletRequest), userAgent(servletRequest));
		return Result.ok();
	}

	static String clientIp(HttpServletRequest request) {
		String forwarded = request.getHeader("X-Forwarded-For");
		String ip = forwarded != null && !forwarded.isBlank() ? forwarded.split(",")[0].trim()
				: request.getRemoteAddr();
		return ip == null ? "unknown" : (ip.length() > 45 ? ip.substring(0, 45) : ip);
	}

	static String userAgent(HttpServletRequest request) {
		String ua = request.getHeader(HttpHeaders.USER_AGENT);
		return ua == null ? "" : (ua.length() > 512 ? ua.substring(0, 512) : ua);
	}

}