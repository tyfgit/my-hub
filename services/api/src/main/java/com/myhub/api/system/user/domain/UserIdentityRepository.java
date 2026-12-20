package com.myhub.api.system.user.domain;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 登录身份仓储端口。
 */
public interface UserIdentityRepository {

	Optional<UserIdentity> findByProviderAndUid(IdentityProvider provider, String providerUid);

	Optional<UserIdentity> findById(Long id);

	Optional<UserIdentity> findByUserIdAndProvider(Long userId, IdentityProvider provider);

	List<UserIdentity> findByUserId(Long userId);

	/**
	 * 新增身份；唯一键冲突时抛出 DataIntegrityViolationException 由应用层转译业务错误码。
	 */
	UserIdentity insert(UserIdentity identity);

	void updateCredential(Long identityId, String credential);

	void updateVerifiedAt(Long identityId, LocalDateTime verifiedAt);

	void softDelete(Long identityId);

	void softDeleteByUserId(Long userId);

	long countByUserId(Long userId);

}