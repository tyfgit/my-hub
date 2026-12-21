package com.myhub.api.system.auth.application;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.system.auth.domain.ClientType;
import com.myhub.api.system.auth.domain.LoginLog;
import com.myhub.api.system.auth.domain.VerificationChannel;
import com.myhub.api.system.auth.domain.VerificationScene;
import com.myhub.api.system.user.application.UserFacade;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * 验证码登录：邮箱 / 手机号验证码校验 → 已有身份直接登录；未注册且开启自动建号时新建账号。
 */
@Service
public class CodeLoginService {

	private final VerificationCodeService verificationCodeService;

	private final AuthAppService authAppService;

	private final AuthProperties properties;

	private final UserFacade userFacade;

	private final LoginLogService loginLogService;

	private final Clock clock;

	public CodeLoginService(VerificationCodeService verificationCodeService, AuthAppService authAppService,
			AuthProperties properties, UserFacade userFacade, LoginLogService loginLogService, Clock clock) {
		this.verificationCodeService = verificationCodeService;
		this.authAppService = authAppService;
		this.properties = properties;
		this.userFacade = userFacade;
		this.loginLogService = loginLogService;
		this.clock = clock;
	}

	public AuthAppService.AuthResult login(String channelRaw, String targetRaw, String code, String clientTypeRaw,
			String ip, String ua) {
		VerificationChannel channel = verificationCodeService.parseChannel(channelRaw);
		verificationCodeService.requireEnabled(channel);
		ClientType clientType = AuthAppService.parseClientType(clientTypeRaw);
		String target = verificationCodeService.verify(channel.code(), targetRaw, VerificationScene.LOGIN, code);
		String loginType = channel.providerCode();

		Optional<UserFacade.UserAccount> existing = userFacade.findByProvider(channel.identityProvider(), target);
		UserFacade.UserAccount user;
		String detail = null;
		if (existing.isPresent()) {
			user = existing.get();
		}
		else {
			if (!properties.getOauth().isAutoCreate()) {
				loginLogService.record(null, target, LoginLog.ACTION_LOGIN, loginType, clientType.name(), ip, ua,
						LoginLog.RESULT_FAILURE, ErrorCode.NOT_FOUND.code(), "验证码登录未找到账号");
				throw new BusinessException(ErrorCode.NOT_FOUND, "账号不存在，请联系管理员或使用账号密码注册");
			}
			user = userFacade.createUser(new UserFacade.CreateUserCommand(defaultNickname(channel, target),
					channel.identityProvider(), target, null, LocalDateTime.now(clock)));
			detail = "验证码首次登录自动建号";
		}
		if (user.disabled()) {
			loginLogService.record(user.id(), target, LoginLog.ACTION_LOGIN, loginType, clientType.name(), ip, ua,
					LoginLog.RESULT_FAILURE, ErrorCode.ACCOUNT_DISABLED.code(), "账号已禁用");
			throw new BusinessException(ErrorCode.ACCOUNT_DISABLED);
		}
		return authAppService.completeLogin(user, loginType, clientType, ip, ua, detail);
	}

	private static String defaultNickname(VerificationChannel channel, String target) {
		if (channel == VerificationChannel.EMAIL) {
			int at = target.indexOf('@');
			String prefix = at > 0 ? target.substring(0, at) : target;
			return prefix.length() > 24 ? prefix.substring(0, 24) : prefix;
		}
		return "用户" + target.substring(target.length() - 4);
	}

}