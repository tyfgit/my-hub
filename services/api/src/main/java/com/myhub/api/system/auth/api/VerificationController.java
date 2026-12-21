package com.myhub.api.system.auth.api;

import com.myhub.api.common.Result;
import com.myhub.api.system.auth.api.dto.AuthResponse;
import com.myhub.api.system.auth.api.dto.LoginByCodeRequest;
import com.myhub.api.system.auth.api.dto.SendCodeRequest;
import com.myhub.api.system.auth.application.AuthAppService;
import com.myhub.api.system.auth.application.CodeLoginService;
import com.myhub.api.system.auth.application.SessionAuthenticator;
import com.myhub.api.system.auth.application.VerificationCodeService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 验证码接口：发送（登录 / 绑定 / 解绑）与验证码登录（邮箱/短信，默认关闭，由 Provider 开关控制）。
 */
@Tag(name = "认证", description = "注册、登录、刷新、登出")
@RestController
@RequestMapping("/api/v1/auth")
public class VerificationController {

	private final VerificationCodeService verificationCodeService;

	private final CodeLoginService codeLoginService;

	public VerificationController(VerificationCodeService verificationCodeService, CodeLoginService codeLoginService) {
		this.verificationCodeService = verificationCodeService;
		this.codeLoginService = codeLoginService;
	}

	@Operation(summary = "发送验证码", description = "渠道 email / sms；scene=login 匿名可调，scene=bind/unbind 需携带 Bearer 令牌")
	@PostMapping("/code/send")
	public Result<Void> sendCode(@Valid @RequestBody SendCodeRequest request,
			@AuthenticationPrincipal SessionAuthenticator.AuthenticatedUser current,
			HttpServletRequest servletRequest) {
		verificationCodeService.send(request.channel(), request.target(), request.scene(),
				current == null ? null : current.userId(), AuthController.clientIp(servletRequest));
		return Result.ok();
	}

	@Operation(summary = "验证码登录", description = "邮箱 / 手机号验证码登录；未启用时返回 A0104；开启自动建号时首次登录自动创建账号")
	@PostMapping("/login/code")
	public Result<AuthResponse> loginByCode(@Valid @RequestBody LoginByCodeRequest request,
			HttpServletRequest servletRequest) {
		AuthAppService.AuthResult result = codeLoginService.login(request.channel(), request.target(), request.code(),
				request.clientType(), AuthController.clientIp(servletRequest), AuthController.userAgent(servletRequest));
		return Result.ok(AuthMapper.toAuthResponse(result));
	}

}