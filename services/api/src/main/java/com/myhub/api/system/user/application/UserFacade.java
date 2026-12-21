package com.myhub.api.system.user.application;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.common.MaskingUtils;
import com.myhub.api.common.PageResult;
import com.myhub.api.common.SnowflakeIdGenerator;
import com.myhub.api.system.user.domain.IdentityProvider;
import com.myhub.api.system.user.domain.User;
import com.myhub.api.system.user.domain.UserIdentity;
import com.myhub.api.system.user.domain.UserIdentityRepository;
import com.myhub.api.system.user.domain.UserRepository;
import com.myhub.api.system.user.domain.UserStatus;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * 用户模块对外门面（其他业务模块只允许通过本类访问 user 模块；入出参不暴露 domain 类型）。
 */
@Service
public class UserFacade {

	/** 用户账户视图：不暴露 domain 枚举，鉴权只需 disabled 标记。 */
	public record UserAccount(Long id, String nickname, String avatarUrl, String status, boolean disabled,
			long permVersion, LocalDateTime lastLoginAt, LocalDateTime createdAt) {
	}

	/**
	 * 身份展示视图：displayValue 已脱敏（用户名原样，邮箱/手机号打码，第三方仅显示“已绑定”）。
	 */
	public record IdentityView(Long id, String provider, String displayValue, LocalDateTime verifiedAt,
			LocalDateTime createdAt) {
	}

	/** 密码凭证查询结果（仅认证模块内部用于校验密码，不得返回给前端）。 */
	public record CredentialRecord(Long userId, String credentialHash) {
	}

	/** 身份原始标识（仅认证 / 绑定模块内部使用，不得直接返回给前端）。 */
	public record IdentitySecret(Long id, String provider, String providerUid) {
	}

	/** 创建用户命令（同时写入首个登录身份）。provider 取 password/email/phone/wechat/qq。 */
	public record CreateUserCommand(String nickname, String provider, String providerUid, String credential,
			LocalDateTime verifiedAt) {
	}

	private final UserRepository userRepository;

	private final UserIdentityRepository identityRepository;

	private final SnowflakeIdGenerator idGenerator;

	public UserFacade(UserRepository userRepository, UserIdentityRepository identityRepository,
			SnowflakeIdGenerator idGenerator) {
		this.userRepository = userRepository;
		this.identityRepository = identityRepository;
		this.idGenerator = idGenerator;
	}

	@Transactional(readOnly = true)
	public Optional<UserAccount> findById(Long id) {
		return userRepository.findById(id).map(UserFacade::toAccount);
	}

	@Transactional(readOnly = true)
	public Optional<UserAccount> findByProvider(String provider, String providerUid) {
		IdentityProvider p = parseProvider(provider);
		String uid = normalizeUid(p, providerUid);
		return identityRepository.findByProviderAndUid(p, uid)
			.flatMap(identity -> userRepository.findById(identity.userId()))
			.map(UserFacade::toAccount);
	}

	@Transactional(readOnly = true)
	public Optional<CredentialRecord> findPasswordCredential(String username) {
		String uid = normalizeUid(IdentityProvider.PASSWORD, username);
		return identityRepository.findByProviderAndUid(IdentityProvider.PASSWORD, uid)
			.filter(UserIdentity::hasCredential)
			.map(identity -> new CredentialRecord(identity.userId(), identity.credential()));
	}

	@Transactional(readOnly = true)
	public Optional<String> findPasswordHash(Long userId) {
		return identityRepository.findByUserIdAndProvider(userId, IdentityProvider.PASSWORD)
			.filter(UserIdentity::hasCredential)
			.map(UserIdentity::credential);
	}

	/**
	 * 创建用户及首个身份；用户名/第三方标识已被占用时抛出对应业务错误。
	 */
	@Transactional
	public UserAccount createUser(CreateUserCommand command) {
		IdentityProvider provider = parseProvider(command.provider());
		String uid = normalizeUid(provider, command.providerUid());
		User user = User.newUser(idGenerator.nextId(), command.nickname());
		try {
			userRepository.insert(user);
			identityRepository.insert(UserIdentity.newIdentity(idGenerator.nextId(), user.id(), provider, uid,
					command.credential(), command.verifiedAt()));
		}
		catch (DataIntegrityViolationException ex) {
			throw duplicateIdentity(provider);
		}
		return findById(user.id()).orElseThrow();
	}

	@Transactional
	public void addIdentity(Long userId, String providerCode, String providerUid, String credential,
			LocalDateTime verifiedAt) {
		if (userRepository.findById(userId).isEmpty()) {
			throw new BusinessException(ErrorCode.USER_NOT_FOUND);
		}
		IdentityProvider provider = parseProvider(providerCode);
		String uid = normalizeUid(provider, providerUid);
		try {
			identityRepository.insert(
					UserIdentity.newIdentity(idGenerator.nextId(), userId, provider, uid, credential, verifiedAt));
		}
		catch (DataIntegrityViolationException ex) {
			throw duplicateIdentity(provider);
		}
	}

	/**
	 * 解绑身份：必须属于当前用户且不能移除最后一个身份。
	 */
	@Transactional
	public void removeIdentity(Long userId, Long identityId) {
		identityRepository.findById(identityId)
			.filter(i -> i.userId().equals(userId))
			.orElseThrow(() -> new BusinessException(ErrorCode.IDENTITY_NOT_FOUND));
		if (identityRepository.countByUserId(userId) <= 1) {
			throw new BusinessException(ErrorCode.LAST_IDENTITY);
		}
		identityRepository.softDelete(identityId);
	}

	/**
	 * 修改指定 provider 的凭证（如修改密码）。
	 */
	@Transactional
	public void updateCredential(Long userId, String providerCode, String credential) {
		IdentityProvider provider = parseProvider(providerCode);
		UserIdentity identity = identityRepository.findByUserIdAndProvider(userId, provider)
			.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "未绑定该登录方式"));
		identityRepository.updateCredential(identity.id(), credential);
	}

	@Transactional(readOnly = true)
	public List<IdentityView> listIdentities(Long userId) {
		return identityRepository.findByUserId(userId).stream().map(UserFacade::toIdentityView).toList();
	}

	/** 查询属于指定用户的身份原始标识（解绑二次确认等内部场景使用）。 */
	@Transactional(readOnly = true)
	public java.util.Optional<IdentitySecret> findIdentityForUser(Long userId, Long identityId) {
		return identityRepository.findById(identityId)
			.filter(i -> i.userId().equals(userId))
			.map(i -> new IdentitySecret(i.id(), i.provider().code(), i.providerUid()));
	}

	/** 用户是否已绑定某类登录方式（如 email / phone）。 */
	@Transactional(readOnly = true)
	public boolean hasProviderIdentity(Long userId, String providerCode) {
		return identityRepository.findByUserIdAndProvider(userId, parseProvider(providerCode)).isPresent();
	}

	@Transactional(readOnly = true)
	public boolean existsById(Long userId) {
		return userRepository.findById(userId).isPresent();
	}

	@Transactional
	public void recordLoginSuccess(Long userId, LocalDateTime at) {
		userRepository.updateLastLoginAt(userId, at);
	}

	@Transactional
	public void updateProfile(Long userId, String nickname, String avatarUrl) {
		userRepository.updateProfile(userId, nickname, avatarUrl);
	}

	@Transactional
	public void changeStatus(Long userId, String statusCode) {
		userRepository.updateStatus(userId, parseStatus(statusCode));
	}

	@Transactional
	public long bumpPermissionVersion(Long userId) {
		return userRepository.incrementPermissionVersion(userId);
	}

	/**
	 * 权限树变更后递增全部用户的权限版本，令所有会话即时重新装载权限。
	 */
	@Transactional
	public long bumpAllPermissionVersions() {
		return userRepository.incrementAllPermissionVersions();
	}

	/**
	 * 逻辑删除用户及其全部登录身份（角色分配由调用方同步解除）。
	 */
	@Transactional
	public void softDeleteUser(Long userId) {
		userRepository.findById(userId).orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
		userRepository.softDelete(userId);
		identityRepository.softDeleteByUserId(userId);
	}

	@Transactional(readOnly = true)
	public PageResult<UserAccount> searchUsers(String keyword, String statusCode, int page, int size) {
		UserStatus status = statusCode == null || statusCode.isBlank() ? null : parseStatus(statusCode);
		PageResult<User> result = userRepository.search(keyword, status, page, size);
		return PageResult.of(result.list().stream().map(UserFacade::toAccount).toList(), result.total(), result.page(),
				result.size());
	}

	public static IdentityProvider parseProvider(String code) {
		try {
			return IdentityProvider.fromCode(code);
		}
		catch (IllegalArgumentException ex) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "不支持的登录方式");
		}
	}

	private static UserStatus parseStatus(String statusCode) {
		try {
			return UserStatus.valueOf(statusCode);
		}
		catch (IllegalArgumentException ex) {
			throw new BusinessException(ErrorCode.BAD_REQUEST, "用户状态取值不合法");
		}
	}

	/**
	 * 用户名、邮箱统一小写归一；手机号去空格；第三方 openid 原样。
	 */
	public static String normalizeUid(IdentityProvider provider, String raw) {
		if (raw == null) {
			return null;
		}
		String trimmed = raw.trim();
		return switch (provider) {
			case PASSWORD, EMAIL -> trimmed.toLowerCase(Locale.ROOT);
			case PHONE -> trimmed.replace(" ", "");
			case WECHAT, QQ -> trimmed;
		};
	}

	private static BusinessException duplicateIdentity(IdentityProvider provider) {
		if (provider == IdentityProvider.PASSWORD) {
			return new BusinessException(ErrorCode.USERNAME_TAKEN);
		}
		return new BusinessException(ErrorCode.IDENTITY_TAKEN);
	}

	private static UserAccount toAccount(User user) {
		return new UserAccount(user.id(), user.nickname(), user.avatarUrl(), user.status().name(),
				user.isDisabled(), user.permVersion(), user.lastLoginAt(), user.createdAt());
	}

	private static IdentityView toIdentityView(UserIdentity identity) {
		String display = switch (identity.provider()) {
			case PASSWORD -> identity.providerUid();
			case EMAIL -> MaskingUtils.maskEmail(identity.providerUid());
			case PHONE -> MaskingUtils.maskPhone(identity.providerUid());
			case WECHAT, QQ -> "已绑定";
		};
		return new IdentityView(identity.id(), identity.provider().code(), display, identity.verifiedAt(),
				identity.createdAt());
	}

}