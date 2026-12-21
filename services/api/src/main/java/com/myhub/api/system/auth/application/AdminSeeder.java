package com.myhub.api.system.auth.application;

import com.myhub.api.common.BusinessException;
import com.myhub.api.system.auth.domain.PasswordPolicy;
import com.myhub.api.system.role.application.RoleFacade;
import com.myhub.api.system.user.application.UserFacade;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 初始超级管理员启动种子：读取 HUB_ADMIN_USERNAME / HUB_ADMIN_PASSWORD，
 * 不存在则创建账号（Argon2id）并授予 SUPER_ADMIN；已存在则跳过，不覆盖密码。
 */
@Component
public class AdminSeeder implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);

	public static final String SUPER_ADMIN_CODE = "SUPER_ADMIN";

	private final AdminProperties adminProperties;

	private final UserFacade userFacade;

	private final RoleFacade roleFacade;

	private final PasswordEncoder passwordEncoder;

	private final Clock clock;

	public AdminSeeder(AdminProperties adminProperties, UserFacade userFacade, RoleFacade roleFacade,
			PasswordEncoder passwordEncoder, Clock clock) {
		this.adminProperties = adminProperties;
		this.userFacade = userFacade;
		this.roleFacade = roleFacade;
		this.passwordEncoder = passwordEncoder;
		this.clock = clock;
	}

	@Override
	public void run(ApplicationArguments args) {
		seed();
	}

	public void seed() {
		String rawUsername = adminProperties.getUsername();
		String rawPassword = adminProperties.getPassword();
		if (rawUsername == null || rawUsername.isBlank()) {
			throw new IllegalStateException("请设置环境变量 HUB_ADMIN_USERNAME");
		}
		if (rawPassword == null || rawPassword.isBlank()) {
			throw new IllegalStateException("请设置环境变量 HUB_ADMIN_PASSWORD");
		}
		String username;
		try {
			username = PasswordPolicy.validateUsername(rawUsername);
			PasswordPolicy.validate(rawPassword);
		}
		catch (BusinessException ex) {
			throw new IllegalStateException("初始管理员配置不合法：" + ex.getMessage());
		}
		if (userFacade.findByProvider("password", username).isPresent()) {
			log.info("initial admin already exists, skip seeding");
			return;
		}
		UserFacade.UserAccount user = userFacade.createUser(new UserFacade.CreateUserCommand("超级管理员", "password",
				username, passwordEncoder.encode(rawPassword), LocalDateTime.now(clock)));
		RoleFacade.RoleView role = roleFacade.findRoleByCode(SUPER_ADMIN_CODE)
			.orElseThrow(() -> new IllegalStateException("缺少内置角色种子 " + SUPER_ADMIN_CODE));
		boolean changed = roleFacade.assignRolesToUser(user.id(), List.of(role.id()));
		log.info("initial admin created: id={}, roleAssigned={}", user.id(), changed);
	}

}