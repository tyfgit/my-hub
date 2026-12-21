package com.myhub.api.system.auth.api;

import com.myhub.api.common.Result;
import com.myhub.api.system.auth.api.dto.BindIdentityRequest;
import com.myhub.api.system.auth.api.dto.BindOAuthRequest;
import com.myhub.api.system.auth.api.dto.IdentityResponse;
import com.myhub.api.system.auth.api.dto.OAuthAuthorizeUrlResponse;
import com.myhub.api.system.auth.api.dto.UnbindIdentityRequest;
import com.myhub.api.system.auth.application.IdentityBindingService;
import com.myhub.api.system.auth.application.OAuthAppService;
import com.myhub.api.system.auth.application.SessionAuthenticator;
import com.myhub.api.system.user.application.UserFacade;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 绑定方式管理（/api/v1/me/identities）：绑定 / 解绑邮箱、手机号与第三方 OAuth。
 */
@Tag(name = "当前用户", description = "个人资料、绑定方式、改密、会话管理")
@RestController
@RequestMapping("/api/v1/me/identities")
@SecurityRequirement(name = "bearerAuth")
public class IdentityController {

	private final IdentityBindingService identityBindingService;

	private final OAuthAppService oauthAppService;

	public IdentityController(IdentityBindingService identityBindingService, OAuthAppService oauthAppService) {
		this.identityBindingService = identityBindingService;
		this.oauthAppService = oauthAppService;
	}

	@Operation(summary = "绑定邮箱 / 手机号", description = "需先调用 /auth/code/send（scene=bind）并传入验证码")
	@PostMapping("/bind")
	public Result<IdentityResponse> bind(@AuthenticationPrincipal SessionAuthenticator.AuthenticatedUser current,
			@Valid @RequestBody BindIdentityRequest request, HttpServletRequest servletRequest) {
		UserFacade.IdentityView view = identityBindingService.bind(current.userId(), request.channel(),
				request.target(), request.code(), AuthController.clientIp(servletRequest),
				AuthController.userAgent(servletRequest));
		return Result.ok(AuthMapper.toIdentityResponse(view));
	}

	@Operation(summary = "解绑登录方式", description = "邮箱/手机号需带请求体 {channel, code}（scene=unbind）；至少保留一种登录方式")
	@DeleteMapping("/{id}")
	public Result<Void> unbind(@AuthenticationPrincipal SessionAuthenticator.AuthenticatedUser current,
			@PathVariable String id, @RequestBody(required = false) UnbindIdentityRequest request,
			HttpServletRequest servletRequest) {
		long identityId;
		try {
			identityId = Long.parseLong(id);
		}
		catch (NumberFormatException ex) {
			throw new com.myhub.api.common.BusinessException(com.myhub.api.common.ErrorCode.BAD_REQUEST, "绑定 ID 不合法");
		}
		identityBindingService.unbind(current.userId(), identityId, request == null ? null : request.channel(),
				request == null ? null : request.code(), AuthController.clientIp(servletRequest),
				AuthController.userAgent(servletRequest));
		return Result.ok();
	}

	@Operation(summary = "获取 OAuth 绑定授权地址", description = "为当前用户发起第三方绑定，返回一次性 state 与授权 URL")
	@GetMapping("/oauth/{provider}/authorize-url")
	public Result<OAuthAuthorizeUrlResponse> oauthAuthorizeUrl(
			@AuthenticationPrincipal SessionAuthenticator.AuthenticatedUser current,
			@PathVariable String provider, @RequestParam(required = false) String redirectUri) {
		OAuthAppService.AuthorizeResult result = oauthAppService.authorizeUrl(provider, current.clientType(),
				redirectUri, current.userId());
		return Result.ok(new OAuthAuthorizeUrlResponse(result.provider(), result.url(), result.state()));
	}

	@Operation(summary = "绑定第三方账号", description = "回调 code + state 完成绑定；state 必须由当前用户发起")
	@PostMapping("/oauth/{provider}/bind")
	public Result<IdentityResponse> bindOAuth(@AuthenticationPrincipal SessionAuthenticator.AuthenticatedUser current,
			@PathVariable String provider, @RequestBody BindOAuthRequest request, HttpServletRequest servletRequest) {
		UserFacade.IdentityView view = oauthAppService.bind(current.userId(), provider, request.code(), request.state(),
				AuthController.clientIp(servletRequest), AuthController.userAgent(servletRequest));
		return Result.ok(AuthMapper.toIdentityResponse(view));
	}

}