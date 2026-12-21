package com.myhub.api.system.user.domain;

import com.myhub.api.common.PageResult;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * 用户仓储端口（领域层接口，基础设施层实现）。
 */
public interface UserRepository {

	Optional<User> findById(Long id);

	User insert(User user);

	void updateProfile(Long userId, String nickname, String avatarUrl);

	void updateStatus(Long userId, UserStatus status);

	void updateLastLoginAt(Long userId, LocalDateTime time);

	/**
	 * 递增权限版本号（权限/角色变更后调用），返回新版本号。
	 */
	long incrementPermissionVersion(Long userId);

	/**
	 * 递增全部未删除用户的权限版本号（权限树变更后调用），返回受影响行数。
	 */
	long incrementAllPermissionVersions();

	void softDelete(Long userId);

	long countAll();

	PageResult<User> search(String keyword, UserStatus status, int page, int size);

}