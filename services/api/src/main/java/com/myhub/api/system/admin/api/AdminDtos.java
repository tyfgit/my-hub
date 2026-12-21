package com.myhub.api.system.admin.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 后台管理接口 DTO 集合（雪花 ID 一律字符串出/入参，避免 JS 精度丢失）。
 */
public final class AdminDtos {

	private AdminDtos() {
	}

	@Schema(description = "用户内嵌角色摘要")
	public record RoleSummaryResponse(@Schema(description = "角色 ID（字符串化）") String id,
			@Schema(description = "角色编码") String code, @Schema(description = "角色名称") String name,
			@Schema(description = "是否启用") boolean enabled) {
	}

	@Schema(description = "后台用户信息")
	public record UserAdminResponse(@Schema(description = "用户 ID（字符串化）") String id,
			@Schema(description = "用户名（密码身份标识）") String username, @Schema(description = "昵称") String nickname,
			@Schema(description = "头像 URL") String avatarUrl, @Schema(description = "状态：NORMAL / DISABLED") String status,
			@Schema(description = "已分配角色") List<RoleSummaryResponse> roles,
			@Schema(description = "最后登录时间") OffsetDateTime lastLoginAt,
			@Schema(description = "创建时间") OffsetDateTime createdAt) {
	}

	@Schema(description = "创建用户请求")
	public record CreateUserRequest(
			@Schema(description = "用户名：4–32 位小写字母、数字或下划线") @NotBlank(message = "用户名不能为空") @Size(min = 4, max = 32, message = "用户名长度需为 4–32 位") String username,
			@Schema(description = "初始密码：8–64 位，需同时包含字母和数字") @NotBlank(message = "密码不能为空") @Size(min = 8, max = 64, message = "密码长度需为 8–64 位") String password,
			@Schema(description = "昵称（可选，默认同用户名）") @Size(max = 32, message = "昵称不能超过 32 个字符") String nickname,
			@Schema(description = "头像 URL（可选）") @Size(max = 255, message = "头像地址不能超过 255 个字符") String avatarUrl,
			@Schema(description = "初始角色 ID 列表（字符串化雪花 ID）") List<String> roleIds) {
	}

	@Schema(description = "更新用户资料请求")
	public record UpdateUserRequest(@Schema(description = "昵称") @NotBlank(message = "昵称不能为空") @Size(max = 32, message = "昵称不能超过 32 个字符") String nickname,
			@Schema(description = "头像 URL（可选，空表示清除）") @Size(max = 255, message = "头像地址不能超过 255 个字符") String avatarUrl) {
	}

	@Schema(description = "启停用户请求")
	public record UpdateUserStatusRequest(@Schema(description = "目标状态：NORMAL 启用 / DISABLED 禁用") @NotBlank(message = "状态不能为空") String status) {
	}

	@Schema(description = "分配用户角色请求（全量替换）")
	public record AssignRolesRequest(@Schema(description = "角色 ID 列表（字符串化雪花 ID）") @NotNull(message = "roleIds 不能为空") List<String> roleIds) {
	}

	@Schema(description = "后台角色信息")
	public record RoleAdminResponse(@Schema(description = "角色 ID（字符串化）") String id,
			@Schema(description = "角色编码") String code, @Schema(description = "角色名称") String name,
			@Schema(description = "数据范围（预留）") int dataScope, @Schema(description = "是否内置角色") boolean builtin,
			@Schema(description = "状态：ENABLED / DISABLED") String status, @Schema(description = "是否启用") boolean enabled,
			@Schema(description = "备注") String remark, @Schema(description = "在用用户数") long userCount,
			@Schema(description = "创建时间") OffsetDateTime createdAt) {
	}

	@Schema(description = "角色下拉选项")
	public record RoleOptionResponse(@Schema(description = "角色 ID（字符串化）") String id,
			@Schema(description = "角色编码") String code, @Schema(description = "角色名称") String name,
			@Schema(description = "是否启用") boolean enabled, @Schema(description = "是否内置角色") boolean builtin) {
	}

	@Schema(description = "角色详情（含已授权限 ID）")
	public record RoleDetailResponse(@Schema(description = "角色信息") RoleAdminResponse role,
			@Schema(description = "已授权限 ID 列表（字符串化）") List<String> permissionIds) {
	}

	@Schema(description = "创建角色请求")
	public record CreateRoleRequest(@Schema(description = "角色编码：2–64 位大写字母、数字或下划线") @NotBlank(message = "角色编码不能为空") @Size(max = 64, message = "角色编码不能超过 64 个字符") String code,
			@Schema(description = "角色名称") @NotBlank(message = "角色名称不能为空") @Size(max = 64, message = "角色名称不能超过 64 个字符") String name,
			@Schema(description = "数据范围（预留，1–9，默认 1）") @Min(1) @Max(9) Integer dataScope,
			@Schema(description = "备注") @Size(max = 255, message = "备注不能超过 255 个字符") String remark) {
	}

	@Schema(description = "编辑角色请求")
	public record UpdateRoleRequest(@Schema(description = "角色名称") @NotBlank(message = "角色名称不能为空") @Size(max = 64, message = "角色名称不能超过 64 个字符") String name,
			@Schema(description = "数据范围（预留，1–9）") @Min(1) @Max(9) Integer dataScope,
			@Schema(description = "状态：ENABLED / DISABLED") @NotBlank(message = "状态不能为空") String status,
			@Schema(description = "备注") @Size(max = 255, message = "备注不能超过 255 个字符") String remark) {
	}

	@Schema(description = "角色授权请求（全量替换）")
	public record AssignPermissionsRequest(@Schema(description = "权限 ID 列表（字符串化雪花 ID）") @NotNull(message = "permissionIds 不能为空") List<String> permissionIds) {
	}

	@Schema(description = "权限维护请求")
	public record PermissionRequest(@Schema(description = "父级 ID（空或 0 表示根节点）") String parentId,
			@Schema(description = "类型：MENU / BUTTON / API") @NotBlank(message = "权限类型不能为空") String type,
			@Schema(description = "权限码：小写字母、数字、冒号或连字符") @NotBlank(message = "权限码不能为空") @Size(max = 128, message = "权限码不能超过 128 个字符") String code,
			@Schema(description = "名称") @NotBlank(message = "权限名称不能为空") @Size(max = 64, message = "权限名称不能超过 64 个字符") String name,
			@Schema(description = "路由路径（MENU 用）") @Size(max = 255, message = "路由路径不能超过 255 个字符") String path,
			@Schema(description = "组件标识（MENU 用）") @Size(max = 255, message = "组件标识不能超过 255 个字符") String component,
			@Schema(description = "图标名") @Size(max = 64, message = "图标名不能超过 64 个字符") String icon,
			@Schema(description = "排序值（越小越靠前）") Integer sort,
			@Schema(description = "是否启用（默认 true）") Boolean enabled) {
	}

	@Schema(description = "权限节点")
	public record PermissionResponse(@Schema(description = "权限 ID（字符串化）") String id,
			@Schema(description = "父级 ID（字符串化，0 表示根）") String parentId,
			@Schema(description = "类型：MENU / BUTTON / API") String type, @Schema(description = "权限码") String code,
			@Schema(description = "名称") String name, @Schema(description = "路由路径") String path,
			@Schema(description = "组件标识") String component, @Schema(description = "图标名") String icon,
			@Schema(description = "排序值") int sort, @Schema(description = "是否启用") boolean enabled,
			@Schema(description = "创建时间") OffsetDateTime createdAt) {
	}

	@Schema(description = "权限树节点")
	public record PermissionNodeResponse(@Schema(description = "节点信息") PermissionResponse node,
			@Schema(description = "子节点") List<PermissionNodeResponse> children) {
	}

	@Schema(description = "登录 / 审计日志")
	public record LoginLogResponse(@Schema(description = "日志 ID（字符串化）") String id,
			@Schema(description = "用户 ID（字符串化，可空）") String userId,
			@Schema(description = "脱敏后的用户名") String usernameMasked, @Schema(description = "动作") String action,
			@Schema(description = "登录方式 / 管理对象类型") String loginType, @Schema(description = "客户端类型") String clientType,
			@Schema(description = "IP") String ip, @Schema(description = "User-Agent") String ua,
			@Schema(description = "结果：SUCCESS / FAILURE") String result,
			@Schema(description = "失败错误码（可空）") String failureCode, @Schema(description = "详情") String detail,
			@Schema(description = "发生时间") OffsetDateTime createdAt) {
	}

}