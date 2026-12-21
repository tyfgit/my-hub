package com.myhub.api.system.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "修改密码请求")
public record ChangePasswordRequest(@Schema(description = "原密码") @NotBlank(message = "原密码不能为空") String oldPassword,
		@Schema(description = "新密码：8–64 位，需同时包含字母和数字") @NotBlank(message = "新密码不能为空") String newPassword) {
}