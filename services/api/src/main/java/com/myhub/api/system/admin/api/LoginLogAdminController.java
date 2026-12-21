package com.myhub.api.system.admin.api;

import com.myhub.api.common.PageResult;
import com.myhub.api.common.Result;
import com.myhub.api.system.auth.application.LoginLogService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台登录 / 账号审计日志查询接口（/api/v1/system/login-logs），权限码 system:log:list。
 */
@Tag(name = "系统-登录日志", description = "登录、登出、刷新、绑定与后台变更审计日志查询")
@RestController
@RequestMapping("/api/v1/system/login-logs")
@SecurityRequirement(name = "bearerAuth")
public class LoginLogAdminController {

	private final LoginLogService loginLogService;

	public LoginLogAdminController(LoginLogService loginLogService) {
		this.loginLogService = loginLogService;
	}

	@Operation(summary = "登录日志分页查询", description = "按时间倒序；可按用户、动作、结果、脱敏用户名关键字过滤")
	@GetMapping
	@PreAuthorize("hasAuthority('system:log:list')")
	public Result<PageResult<AdminDtos.LoginLogResponse>> list(@RequestParam(required = false) Long userId,
			@RequestParam(required = false) String action, @RequestParam(required = false) String result,
			@RequestParam(required = false) String keyword, @RequestParam(defaultValue = "1") int page,
			@RequestParam(defaultValue = "20") int size) {
		PageResult<LoginLogService.LoginLogView> found = loginLogService.search(userId, action, result, keyword, page,
				size);
		return Result.ok(PageResult.of(found.list().stream().map(AdminMapper::toLoginLog).toList(), found.total(),
				found.page(), found.size()));
	}

}