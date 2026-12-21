package com.myhub.api.system.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "账号密码注册请求")
public record RegisterRequest(@Schema(description = "用户名：4–32 位小写字母、数字或下划线") @NotBlank(message = "用户名不能为空") @Size(min = 4, max = 32, message = "用户名长度需为 4–32 位") String username,
		@Schema(description = "密码：8–64 位，需同时包含字母和数字") @NotBlank(message = "密码不能为空") @Size(min = 8, max = 64, message = "密码长度需为 8–64 位") String password,
		@Schema(description = "昵称（可选，默认同用户名）") @Size(max = 32, message = "昵称不能超过 32 个字符") String nickname) {
}