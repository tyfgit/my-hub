package com.myhub.api.system.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Set;

@Schema(description = "当前用户信息")
public record UserResponse(@Schema(description = "用户 ID（字符串化雪花 ID）") String id,
		@Schema(description = "用户名") String username, @Schema(description = "昵称") String nickname,
		@Schema(description = "头像 URL") String avatarUrl, @Schema(description = "状态：NORMAL / DISABLED") String status,
		@Schema(description = "权限码集合") Set<String> permissions) {
}