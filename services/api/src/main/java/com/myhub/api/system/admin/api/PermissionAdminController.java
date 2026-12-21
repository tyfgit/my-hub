package com.myhub.api.system.admin.api;

import com.myhub.api.common.Result;
import com.myhub.api.system.admin.application.PermissionAdminService;
import com.myhub.api.system.permission.application.PermissionFacade;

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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 后台权限树维护接口（/api/v1/system/permissions），权限码 system:permission:*。
 */
@Tag(name = "系统-权限管理", description = "权限树查询、节点新增、编辑、删除")
@RestController
@RequestMapping("/api/v1/system/permissions")
@SecurityRequirement(name = "bearerAuth")
public class PermissionAdminController {

	private final PermissionAdminService permissionAdminService;

	public PermissionAdminController(PermissionAdminService permissionAdminService) {
		this.permissionAdminService = permissionAdminService;
	}

	@Operation(summary = "权限树", description = "返回全部权限节点（菜单、按钮、接口）的树形结构")
	@GetMapping("/tree")
	@PreAuthorize("hasAuthority('system:permission:list')")
	public Result<List<AdminDtos.PermissionNodeResponse>> tree() {
		return Result.ok(permissionAdminService.tree().stream().map(AdminMapper::toPermissionNode).toList());
	}

	@Operation(summary = "新增权限节点", description = "变更后所有会话权限即时重新装载")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('system:permission:create')")
	public Result<AdminDtos.PermissionResponse> create(@Valid @RequestBody AdminDtos.PermissionRequest request,
			HttpServletRequest servletRequest) {
		PermissionFacade.PermissionView created = permissionAdminService.create(toInput(request),
				WebRequests.clientIp(servletRequest), WebRequests.userAgent(servletRequest));
		return Result.ok(AdminMapper.toPermission(created));
	}

	@Operation(summary = "编辑权限节点")
	@PutMapping("/{id}")
	@PreAuthorize("hasAuthority('system:permission:update')")
	public Result<AdminDtos.PermissionResponse> update(@PathVariable Long id,
			@Valid @RequestBody AdminDtos.PermissionRequest request, HttpServletRequest servletRequest) {
		PermissionFacade.PermissionView updated = permissionAdminService.update(id, toInput(request),
				WebRequests.clientIp(servletRequest), WebRequests.userAgent(servletRequest));
		return Result.ok(AdminMapper.toPermission(updated));
	}

	@Operation(summary = "删除权限节点", description = "存在子节点或被角色引用时不可删除")
	@DeleteMapping("/{id}")
	@PreAuthorize("hasAuthority('system:permission:delete')")
	public Result<Void> delete(@PathVariable Long id, HttpServletRequest servletRequest) {
		permissionAdminService.delete(id, WebRequests.clientIp(servletRequest),
				WebRequests.userAgent(servletRequest));
		return Result.ok();
	}

	private static PermissionFacade.PermissionInput toInput(AdminDtos.PermissionRequest request) {
		Long parentId = request.parentId() == null || request.parentId().isBlank() ? 0L
				: AdminMapper.parseId(request.parentId());
		return new PermissionFacade.PermissionInput(parentId, request.type(), request.code(), request.name(),
				request.path(), request.component(), request.icon(), request.sort(), request.enabled());
	}

}