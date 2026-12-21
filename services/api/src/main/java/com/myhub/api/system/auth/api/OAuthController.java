package com.myhub.api.system.auth.api;

import com.myhub.api.common.Result;
import com.myhub.api.system.auth.api.dto.AuthResponse;
import com.myhub.api.system.auth.api.dto.LoginByOAuthRequest;
import com.myhub.api.system.auth.api.dto.OAuthAuthorizeUrlResponse;
import com.myhub.api.system.auth.application.AuthAppService;
import com.myhub.api.system.auth.application.OAuthAppService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 第三方 OAuth2 登录接口（微信 / QQ，默认关闭，由 Provider 开关控制）。
 */
@Tag(name = "认证", description = "注册、登录、刷新、登出")
@RestController
@RequestMapping("/api/v1/auth")
public class OAuthController {

	private final OAuthAppService oauthAppService;

	public OAuthController(OAuthAppService oauthAppService) {
		this.oauthAppService = oauthAppService;
	}

	@Operation(summary = "获取 OAuth 授权地址", description = "provider=wechat|qq；返回一次性 state（Redis 5 分钟）与授权页 URL")
	@GetMapping("/oauth/{provider}/authorize-url")
	public Result<OAuthAuthorizeUrlResponse> authorizeUrl(@PathVariable String provider,
			@RequestParam(required = false) String clientType, @RequestParam(required = false) String redirectUri) {
		OAuthAppService.AuthorizeResult result = oauthAppService.authorizeUrl(provider, clientType, redirectUri, null);
		return Result.ok(new OAuthAuthorizeUrlResponse(result.provider(), result.url(), result.state()));
	}

	@Operation(summary = "OAuth 回调登录", description = "校验一次性 state → code 换资料 → 登录；未绑定且开启 auto-create 时自动建号")
	@PostMapping("/login/oauth/{provider}")
	public Result<AuthResponse> loginByOAuth(@PathVariable String provider, @Valid @RequestBody LoginByOAuthRequest request,
			HttpServletRequest servletRequest) {
		AuthAppService.AuthResult result = oauthAppService.login(provider, request.code(), request.state(),
				request.clientType(), AuthController.clientIp(servletRequest), AuthController.userAgent(servletRequest));
		return Result.ok(AuthMapper.toAuthResponse(result));
	}

}