package com.myhub.api.system.auth.application;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.system.auth.domain.LoginLog;
import com.myhub.api.system.auth.domain.VerificationChannel;
import com.myhub.api.system.auth.domain.VerificationScene;
import com.myhub.api.system.user.application.UserFacade;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 当前用户登录方式（身份）绑定 / 解绑：邮箱与手机号必须通过原渠道验证码验证；至少保留一种身份（由 UserFacade 保证）。
 */
@Service
public class IdentityBindingService {

	private final VerificationCodeService verificationCodeService;

	private final AuthAppService authAppService;

	private final UserFacade userFacade;

	private final LoginLogService loginLogService;

	private final Clock clock;

	public IdentityBindingService(VerificationCodeService verificationCodeService, AuthAppService authAppService,
			UserFacade userFacade, LoginLogService loginLogService, Clock clock) {
		this.verificationCodeService = verificationCodeService;
		this.authAppService = authAppService;
		this.userFacade = userFacade;
		this.loginLogService = loginLogService;
		this.clock = clock;
	}

	public List<UserFacade.IdentityView> list(Long userId) {
		return userFacade.listIdentities(userId);
	}

	/**
	 * 绑定邮箱 / 手机号：校验验证码（scene=bind）→ 写入身份 → 写审计日志。
	 */
	public UserFacade.IdentityView bind(Long userId, String channelRaw, String targetRaw, String code, String ip,
			String ua) {
		VerificationChannel channel = verificationCodeService.parseChannel(channelRaw);
		verificationCodeService.requireEnabled(channel);
		if (userFacade.hasProviderIdentity(userId, channel.identityProvider())) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "当前账号已绑定该类登录方式，请先解绑");
		}
		String target = verificationCodeService.verify(channel.code(), targetRaw, VerificationScene.BIND, code);
		userFacade.addIdentity(userId, channel.identityProvider(), target, null, LocalDateTime.now(clock));
		loginLogService.record(userId, authAppService.usernameOf(userId), LoginLog.ACTION_BIND,
				channel.providerCode(), null, ip, ua, LoginLog.RESULT_SUCCESS, null, null);
		return userFacade.listIdentities(userId)
			.stream()
			.filter(i -> channel.identityProvider().equals(i.provider()))
			.findFirst()
			.orElseThrow(() -> new BusinessException(ErrorCode.IDENTITY_NOT_FOUND));
	}

	/**
	 * 解绑身份：邮箱 / 手机号需要对原目标验证码二次确认（scene=unbind）；密码 / OAuth 直接解绑；至少保留一种身份。
	 */
	public void unbind(Long userId, Long identityId, String channelRaw, String code, String ip, String ua) {
		UserFacade.IdentitySecret identity = userFacade.findIdentityForUser(userId, identityId)
			.orElseThrow(() -> new BusinessException(ErrorCode.IDENTITY_NOT_FOUND));
		VerificationChannel channel = channelOf(identity.provider());
		if (channel != null) {
			if (channelRaw != null && !channelRaw.isBlank()
					&& verificationCodeService.parseChannel(channelRaw) != channel) {
				throw new BusinessException(ErrorCode.BAD_REQUEST, "验证码渠道与待解绑身份不匹配");
			}
			verificationCodeService.verify(channel.code(), identity.providerUid(), VerificationScene.UNBIND, code);
		}
		userFacade.removeIdentity(userId, identityId);
		loginLogService.record(userId, authAppService.usernameOf(userId), LoginLog.ACTION_UNBIND, identity.provider(),
				null, ip, ua, LoginLog.RESULT_SUCCESS, null, null);
	}

	private static VerificationChannel channelOf(String provider) {
		if ("email".equals(provider)) {
			return VerificationChannel.EMAIL;
		}
		if ("phone".equals(provider)) {
			return VerificationChannel.SMS;
		}
		return null;
	}

}