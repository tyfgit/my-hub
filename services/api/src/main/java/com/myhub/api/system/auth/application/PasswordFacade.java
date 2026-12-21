package com.myhub.api.system.auth.application;

import com.myhub.api.system.auth.domain.PasswordPolicy;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * 密码规则门面（供其他模块创建账号/重置密码时复用，避免跨模块依赖 auth.domain 的 PasswordPolicy）。
 */
@Service
public class PasswordFacade {

	private final PasswordEncoder passwordEncoder;

	public PasswordFacade(PasswordEncoder passwordEncoder) {
		this.passwordEncoder = passwordEncoder;
	}

	/**
	 * 校验并归一化用户名；不合法抛 BAD_REQUEST。
	 */
	public String validateAndNormalizeUsername(String rawUsername) {
		return PasswordPolicy.validateUsername(rawUsername);
	}

	/**
	 * 校验密码强度；不合法抛 WEAK_PASSWORD。
	 */
	public void validatePassword(String rawPassword) {
		PasswordPolicy.validate(rawPassword);
	}

	/**
	 * 使用 Argon2id 对明文密码哈希。
	 */
	public String encode(String rawPassword) {
		return passwordEncoder.encode(rawPassword);
	}

}