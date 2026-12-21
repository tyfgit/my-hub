package com.myhub.api.system.auth.application;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.common.SecureTokens;
import com.myhub.api.system.auth.domain.VerificationChannel;
import com.myhub.api.system.auth.domain.VerificationCodeSender;
import com.myhub.api.system.auth.domain.VerificationCodeStore;
import com.myhub.api.system.auth.domain.VerificationResult;
import com.myhub.api.system.auth.domain.VerificationScene;
import com.myhub.api.system.user.application.UserFacade;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 验证码用例编排（邮箱 / 短信共用）：开关校验、目标归一校验、三层限频、冷却、发送、原子校验。
 * 6 位数字码 5 分钟有效、60s 重发间隔、错误 5 次作废；同目标每日上限 10 封、同 IP 每小时 20 次。
 */
@Service
public class VerificationCodeService {

	public static final int MAX_ATTEMPTS = 5;

	public static final int DAILY_LIMIT_PER_TARGET = 10;

	public static final int HOURLY_LIMIT_PER_IP = 20;

	private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

	private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");

	private final AuthProperties properties;

	private final VerificationCodeStore store;

	private final VerificationCodeSender sender;

	private final UserFacade userFacade;

	private final Clock clock;

	public VerificationCodeService(AuthProperties properties, VerificationCodeStore store,
			VerificationCodeSender sender, UserFacade userFacade, Clock clock) {
		this.properties = properties;
		this.store = store;
		this.sender = sender;
		this.userFacade = userFacade;
		this.clock = clock;
	}

	/**
	 * 发送验证码。
	 * @param userId 当前登录用户（scene=bind/unbind 时必填，用于确认目标归属）
	 */
	public void send(String channelRaw, String targetRaw, String sceneRaw, Long userId, String ip) {
		VerificationChannel channel = parseChannel(channelRaw);
		VerificationScene scene = parseScene(sceneRaw);
		requireEnabled(channel);
		String target = normalizeTarget(channel, targetRaw);
		if (scene != VerificationScene.LOGIN) {
			if (userId == null) {
				throw new BusinessException(ErrorCode.UNAUTHENTICATED);
			}
			if (scene == VerificationScene.BIND) {
				checkBindTargetAvailable(userId, channel, target);
			}
			else {
				checkUnbindTargetOwned(userId, channel, target);
			}
		}
		if (ip != null && !ip.isBlank()) {
			long ipCount = store.incrementCounter("hub:code:ip:" + ip, Duration.ofHours(1));
			if (ipCount > HOURLY_LIMIT_PER_IP) {
				throw new BusinessException(ErrorCode.RATE_LIMITED, "请求过于频繁，请稍后再试");
			}
		}
		long dailyCount = store.incrementCounter(dailyKey(channel, target), ttlToEndOfDay());
		if (dailyCount > DAILY_LIMIT_PER_TARGET) {
			throw new BusinessException(ErrorCode.RATE_LIMITED, "该目标今日验证码发送次数已达上限");
		}
		if (!store.tryAcquireCooldown(channel, scene, target)) {
			throw new BusinessException(ErrorCode.RATE_LIMITED, "验证码发送过于频繁，请 60 秒后再试");
		}
		String code = SecureTokens.randomDigits6();
		try {
			sender.send(channel, target, scene, code);
		}
		catch (RuntimeException ex) {
			store.releaseCooldown(channel, scene, target);
			throw ex;
		}
		store.save(channel, scene, target, code);
	}

	/**
	 * 校验验证码（一次性消费）；返回校验通过的目标（已归一化）。
	 */
	public String verify(String channelRaw, String targetRaw, VerificationScene scene, String code) {
		VerificationChannel channel = parseChannel(channelRaw);
		requireEnabled(channel);
		String target = normalizeTarget(channel, targetRaw);
		if (code == null || code.isBlank()) {
			throw new BusinessException(ErrorCode.VERIFICATION_CODE_WRONG);
		}
		VerificationResult result = store.verifyAndConsume(channel, scene, target, code.trim(), MAX_ATTEMPTS);
		return switch (result) {
			case OK -> target;
			case EXPIRED -> throw new BusinessException(ErrorCode.VERIFICATION_CODE_EXPIRED);
			case LOCKED -> throw new BusinessException(ErrorCode.VERIFICATION_CODE_EXPIRED, "验证码错误次数过多已作废，请重新获取");
			case WRONG -> throw new BusinessException(ErrorCode.VERIFICATION_CODE_WRONG);
		};
	}

	public VerificationChannel parseChannel(String raw) {
		try {
			return VerificationChannel.fromCode(raw);
		}
		catch (IllegalArgumentException ex) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "channel 仅支持 email / sms");
		}
	}

	public VerificationScene parseScene(String raw) {
		try {
			return VerificationScene.fromCode(raw);
		}
		catch (IllegalArgumentException ex) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "scene 仅支持 login / bind / unbind");
		}
	}

	public void requireEnabled(VerificationChannel channel) {
		if (!properties.isProviderEnabled(channel.providerCode())) {
			throw new BusinessException(ErrorCode.PROVIDER_DISABLED,
					channel == VerificationChannel.EMAIL ? "邮箱验证码登录未启用" : "手机验证码登录未启用");
		}
	}

	public String normalizeTarget(VerificationChannel channel, String raw) {
		String value = raw == null ? "" : raw.trim();
		if (channel == VerificationChannel.EMAIL) {
			value = value.toLowerCase(Locale.ROOT);
			if (value.length() > 190 || !EMAIL_PATTERN.matcher(value).matches()) {
				throw new BusinessException(ErrorCode.BAD_REQUEST, "邮箱格式不正确");
			}
			return value;
		}
		value = value.replace(" ", "");
		if (!PHONE_PATTERN.matcher(value).matches()) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "手机号格式不正确");
		}
		return value;
	}

	private void checkBindTargetAvailable(Long userId, VerificationChannel channel, String target) {
		if (userFacade.hasProviderIdentity(userId, channel.identityProvider())) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "当前账号已绑定该类登录方式，请先解绑");
		}
		if (userFacade.findByProvider(channel.identityProvider(), target).isPresent()) {
			throw new BusinessException(ErrorCode.IDENTITY_TAKEN);
		}
	}

	private void checkUnbindTargetOwned(Long userId, VerificationChannel channel, String target) {
		boolean owned = userFacade.listIdentities(userId)
			.stream()
			.anyMatch(i -> channel.identityProvider().equals(i.provider()));
		if (!owned) {
			throw new BusinessException(ErrorCode.IDENTITY_NOT_FOUND, "当前账号未绑定该登录方式");
		}
		// 校验目标与账号内该身份一致，避免向非本人目标发码
		boolean sameTarget = userFacade.findByProvider(channel.identityProvider(), target)
			.map(u -> u.id().equals(userId))
			.orElse(false);
		if (!sameTarget) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "目标与当前账号绑定的登录方式不一致");
		}
	}

	private Duration ttlToEndOfDay() {
		ZoneId zone = clock.getZone();
		var now = java.time.ZonedDateTime.now(clock);
		var endOfDay = LocalDate.now(clock).plusDays(1).atStartOfDay(zone);
		Duration base = Duration.between(now.toInstant(), endOfDay.toInstant());
		return base.isNegative() || base.isZero() ? Duration.ofHours(24) : base;
	}

	private static String dailyKey(VerificationChannel channel, String target) {
		return "hub:code:daily:%s:%s".formatted(channel.code(), target);
	}

}