package com.myhub.api.system.admin.api;

import com.myhub.api.common.PageResult;
import com.myhub.api.common.Result;
import com.myhub.api.system.admin.application.RoleAdminService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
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

import java.util.List;

/**
 * 后台角色管理接口（/api/v1/system/roles），权限码 system:role:*。
 */
@Tag(name = "系统-角色管理", description = "角色分页、创建、编辑、删除、授权")
@RestController
@RequestMapping("/api/v1/system/roles")
@SecurityRequirement(name = "bearerAuth")
public class RoleAdminController {

	private final RoleAdminService roleAdminService;

	public RoleAdminController(RoleAdminService roleAdminService) {
		this.roleAdminService = roleAdminService;
	}

	@Operation(summary = "角色分页列表")
	@GetMapping
	@PreAuthorize("hasAuthority('system:role:list')")
	public Result<PageResult<AdminDtos.RoleAdminResponse>> list(@RequestParam(required = false) String keyword,
			@RequestParam(required = false) String status, @RequestParam(defaultValue = "1") int page,
			@RequestParam(defaultValue = "20") int size) {
		PageResult<RoleAdminService.RoleAdminView> found = roleAdminService.search(keyword, status, page, size);
		return Result.ok(PageResult.of(found.list().stream().map(AdminMapper::toRole).toList(), found.total(),
				found.page(), found.size()));
	}

	@Operation(summary = "角色下拉选项", description = "分配用户角色 / 角色授权页使用")
	@GetMapping("/options")
	@PreAuthorize("hasAnyAuthority('system:role:list', 'system:user:list')")
	public Result<List<AdminDtos.RoleOptionResponse>> options() {
		return Result.ok(roleAdminService.listOptions().stream().map(AdminMapper::toRoleOption).toList());
	}

	@Operation(summary = "角色详情（含已授权限 ID）")
	@GetMapping("/{id}")
	@PreAuthorize("hasAuthority('system:role:list')")
	public Result<AdminDtos.RoleDetailResponse> detail(@PathVariable Long id) {
		RoleAdminService.RoleAdminView role = roleAdminService.get(id);
		List<String> permissionIds = roleAdminService.permissionIdsOf(id).stream().map(String::valueOf).toList();
		return Result.ok(new AdminDtos.RoleDetailResponse(AdminMapper.toRole(role), permissionIds));
	}

	@Operation(summary = "创建角色")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('system:role:create')")
	public Result<AdminDtos.RoleAdminResponse> create(@Valid @RequestBody AdminDtos.CreateRoleRequest request,
			HttpServletRequest servletRequest) {
		int dataScope = request.dataScope() == null ? 1 : request.dataScope();
		return Result.ok(AdminMapper.toRole(roleAdminService.create(request.code(), request.name(), dataScope,
				request.remark(), WebRequests.clientIp(servletRequest), WebRequests.userAgent(servletRequest))));
	}

	@Operation(summary = "编辑角色", description = "内置角色不可修改；状态变化即时影响该角色下用户权限")
	@PutMapping("/{id}")
	@PreAuthorize("hasAuthority('system:role:update')")
	public Result<AdminDtos.RoleAdminResponse> update(@PathVariable Long id,
			@Valid @RequestBody AdminDtos.UpdateRoleRequest request, HttpServletRequest servletRequest) {
		int dataScope = request.dataScope() == null ? 1 : request.dataScope();
		return Result.ok(AdminMapper.toRole(roleAdminService.update(id, request.name(), dataScope, request.status(),
				request.remark(), WebRequests.clientIp(servletRequest), WebRequests.userAgent(servletRequest))));
	}

	@Operation(summary = "删除角色", description = "内置角色与仍被用户引用的角色不可删除")
	@DeleteMapping("/{id}")
	@PreAuthorize("hasAuthority('system:role:delete')")
	public Result<Void> delete(@PathVariable Long id, HttpServletRequest servletRequest) {
		roleAdminService.delete(id, WebRequests.clientIp(servletRequest), WebRequests.userAgent(servletRequest));
		return Result.ok();
	}

	@Operation(summary = "角色授权（全量替换）", description = "更新后该角色下用户权限即时生效")
	@PutMapping("/{id}/permissions")
	@PreAuthorize("hasAuthority('system:role:assign')")
	public Result<List<String>> assignPermissions(@PathVariable Long id,
			@Valid @RequestBody AdminDtos.AssignPermissionsRequest request, HttpServletRequest servletRequest) {
		List<Long> ids = roleAdminService.assignPermissions(id, AdminMapper.parseIds(request.permissionIds()),
				WebRequests.clientIp(servletRequest), WebRequests.userAgent(servletRequest));
		return Result.ok(ids.stream().map(String::valueOf).toList());
	}

}