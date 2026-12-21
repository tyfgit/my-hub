package com.myhub.api.system.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "账号密码登录请求")
public record LoginByPasswordRequest(@Schema(description = "用户名") @NotBlank(message = "用户名不能为空") String username,
		@Schema(description = "密码") @NotBlank(message = "密码不能为空") String password,
		@Schema(description = "客户端类型：ADMIN / WEB / MOBILE，默认 WEB") String clientType) {
}