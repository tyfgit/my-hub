package com.myhub.api.system.auth.api;

import com.myhub.api.common.Result;
import com.myhub.api.system.auth.api.dto.ChangePasswordRequest;
import com.myhub.api.system.auth.api.dto.IdentityResponse;
import com.myhub.api.system.auth.api.dto.SessionResponse;
import com.myhub.api.system.auth.api.dto.UserResponse;
import com.myhub.api.system.auth.application.AuthAppService;
import com.myhub.api.system.auth.application.SessionAuthenticator;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 当前用户接口（/api/v1/me）：资料、绑定方式、改密、多端会话。
 */
@Tag(name = "当前用户", description = "个人资料、绑定方式、改密、会话管理")
@RestController
@RequestMapping("/api/v1/me")
@SecurityRequirement(name = "bearerAuth")
public class MeController {

	private final AuthAppService authAppService;

	public MeController(AuthAppService authAppService) {
		this.authAppService = authAppService;
	}

	@Operation(summary = "当前用户信息", description = "返回用户资料与权限码集合")
	@GetMapping
	public Result<UserResponse> me(@AuthenticationPrincipal SessionAuthenticator.AuthenticatedUser current) {
		return Result.ok(AuthMapper.toUserResponse(authAppService.me(current.userId())));
	}

	@Operation(summary = "我的绑定方式", description = "返回已脱敏的登录方式列表")
	@GetMapping("/identities")
	public Result<List<IdentityResponse>> identities(
			@AuthenticationPrincipal SessionAuthenticator.AuthenticatedUser current) {
		return Result.ok(authAppService.identities(current.userId())
			.stream()
			.map(AuthMapper::toIdentityResponse)
			.toList());
	}

	@Operation(summary = "修改密码", description = "校验原密码；修改成功后吊销其他端会话与刷新令牌")
	@PutMapping("/password")
	public Result<Void> changePassword(@AuthenticationPrincipal SessionAuthenticator.AuthenticatedUser current,
			@Valid @RequestBody ChangePasswordRequest request, HttpServletRequest servletRequest) {
		authAppService.changePassword(current, request.oldPassword(), request.newPassword(),
				AuthController.clientIp(servletRequest), AuthController.userAgent(servletRequest));
		return Result.ok();
	}

	@Operation(summary = "我的登录会话", description = "列出当前用户各端会话（不含令牌）")
	@GetMapping("/sessions")
	public Result<List<SessionResponse>> sessions(
			@AuthenticationPrincipal SessionAuthenticator.AuthenticatedUser current) {
		return Result.ok(authAppService.listSessions(current.userId(), current.accessToken())
			.stream()
			.map(AuthMapper::toSessionResponse)
			.toList());
	}

	@Operation(summary = "下线指定端会话", description = "删除该端 Redis 会话并吊销该端刷新令牌")
	@DeleteMapping("/sessions/{clientType}")
	public Result<Void> removeSession(@AuthenticationPrincipal SessionAuthenticator.AuthenticatedUser current,
			@PathVariable String clientType, HttpServletRequest servletRequest) {
		authAppService.removeSession(current.userId(), clientType, AuthController.clientIp(servletRequest),
				AuthController.userAgent(servletRequest));
		return Result.ok();
	}

}