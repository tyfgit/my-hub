package com.myhub.api.system.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "认证结果：令牌对 + 用户信息")
public record AuthResponse(@Schema(description = "令牌对") TokenResponse tokens,
		@Schema(description = "用户信息") UserResponse user) {
}