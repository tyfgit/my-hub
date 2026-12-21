package com.myhub.api.system.admin.api;

import com.myhub.api.common.PageResult;
import com.myhub.api.common.Result;
import com.myhub.api.system.admin.application.UserAdminService;
import com.myhub.api.system.auth.application.SessionAuthenticator;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台用户管理接口（/api/v1/system/users），权限码 system:user:*。
 */
@Tag(name = "系统-用户管理", description = "用户分页、创建、资料、启停、删除、分配角色、强制下线")
@RestController
@RequestMapping("/api/v1/system/users")
@SecurityRequirement(name = "bearerAuth")
public class UserAdminController {

	private final UserAdminService userAdminService;

	public UserAdminController(UserAdminService userAdminService) {
		this.userAdminService = userAdminService;
	}

	@Operation(summary = "用户分页列表")
	@GetMapping
	@PreAuthorize("hasAuthority('system:user:list')")
	public Result<PageResult<AdminDtos.UserAdminResponse>> list(@RequestParam(required = false) String keyword,
			@RequestParam(required = false) String status, @RequestParam(defaultValue = "1") int page,
			@RequestParam(defaultValue = "20") int size) {
		PageResult<UserAdminService.UserAdminView> found = userAdminService.search(keyword, status, page, size);
		return Result.ok(PageResult.of(found.list().stream().map(AdminMapper::toUser).toList(), found.total(),
				found.page(), found.size()));
	}

	@Operation(summary = "用户详情")
	@GetMapping("/{id}")
	@PreAuthorize("hasAuthority('system:user:list')")
	public Result<AdminDtos.UserAdminResponse> detail(@PathVariable Long id) {
		return Result.ok(AdminMapper.toUser(userAdminService.get(id)));
	}

	@Operation(summary = "创建用户")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('system:user:create')")
	public Result<AdminDtos.UserAdminResponse> create(@Valid @RequestBody AdminDtos.CreateUserRequest request,
			HttpServletRequest servletRequest,
			@AuthenticationPrincipal SessionAuthenticator.AuthenticatedUser current) {
		UserAdminService.CreateUserCommand command = new UserAdminService.CreateUserCommand(request.username(),
				request.password(), request.nickname(), request.avatarUrl(), AdminMapper.parseIds(request.roleIds()));
		return Result.ok(AdminMapper.toUser(userAdminService.create(command, current.userId(),
				WebRequests.clientIp(servletRequest), WebRequests.userAgent(servletRequest))));
	}

	@Operation(summary = "更新用户资料")
	@PutMapping("/{id}")
	@PreAuthorize("hasAuthority('system:user:update')")
	public Result<AdminDtos.UserAdminResponse> update(@PathVariable Long id,
			@Valid @RequestBody AdminDtos.UpdateUserRequest request, HttpServletRequest servletRequest,
			@AuthenticationPrincipal SessionAuthenticator.AuthenticatedUser current) {
		UserAdminService.UpdateUserCommand command = new UserAdminService.UpdateUserCommand(request.nickname(),
				request.avatarUrl());
		return Result.ok(AdminMapper.toUser(userAdminService.updateProfile(id, command, current.userId(),
				WebRequests.clientIp(servletRequest), WebRequests.userAgent(servletRequest))));
	}

	@Operation(summary = "启停用户", description = "禁用后即时吊销该用户全部会话")
	@PutMapping("/{id}/status")
	@PreAuthorize("hasAuthority('system:user:update')")
	public Result<AdminDtos.UserAdminResponse> updateStatus(@PathVariable Long id,
			@Valid @RequestBody AdminDtos.UpdateUserStatusRequest request, HttpServletRequest servletRequest,
			@AuthenticationPrincipal SessionAuthenticator.AuthenticatedUser current) {
		return Result.ok(AdminMapper.toUser(userAdminService.changeStatus(id, request.status(), current.userId(),
				WebRequests.clientIp(servletRequest), WebRequests.userAgent(servletRequest))));
	}

	@Operation(summary = "分配用户角色", description = "全量替换；变更后权限即时生效")
	@PutMapping("/{id}/roles")
	@PreAuthorize("hasAuthority('system:user:update')")
	public Result<AdminDtos.UserAdminResponse> assignRoles(@PathVariable Long id,
			@Valid @RequestBody AdminDtos.AssignRolesRequest request, HttpServletRequest servletRequest,
			@AuthenticationPrincipal SessionAuthenticator.AuthenticatedUser current) {
		return Result.ok(AdminMapper.toUser(userAdminService.assignRoles(id,
				AdminMapper.parseIds(request.roleIds()), current.userId(), WebRequests.clientIp(servletRequest),
				WebRequests.userAgent(servletRequest))));
	}

	@Operation(summary = "删除用户", description = "逻辑删除；不能删除当前登录账号")
	@DeleteMapping("/{id}")
	@PreAuthorize("hasAuthority('system:user:delete')")
	public Result<Void> delete(@PathVariable Long id, HttpServletRequest servletRequest,
			@AuthenticationPrincipal SessionAuthenticator.AuthenticatedUser current) {
		userAdminService.delete(id, current.userId(), WebRequests.clientIp(servletRequest),
				WebRequests.userAgent(servletRequest));
		return Result.ok();
	}

	@Operation(summary = "强制下线", description = "删除该用户全部 Redis 会话并吊销刷新令牌")
	@DeleteMapping("/{id}/sessions")
	@PreAuthorize("hasAuthority('system:user:kick')")
	public Result<Void> kick(@PathVariable Long id, HttpServletRequest servletRequest,
			@AuthenticationPrincipal SessionAuthenticator.AuthenticatedUser current) {
		userAdminService.kickAll(id, current.userId(), WebRequests.clientIp(servletRequest),
				WebRequests.userAgent(servletRequest));
		return Result.ok();
	}

}