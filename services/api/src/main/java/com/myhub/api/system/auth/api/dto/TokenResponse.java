package com.myhub.api.system.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "令牌对")
public record TokenResponse(@Schema(description = "访问令牌：放入 Authorization: Bearer <token>") String accessToken,
		@Schema(description = "刷新令牌：仅用于 POST /api/v1/auth/refresh") String refreshToken,
		@Schema(description = "访问令牌有效期（秒）") long expiresInSeconds, @Schema(description = "令牌类型") String tokenType) {
}