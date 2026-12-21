package com.myhub.api.system.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "刷新令牌请求")
public record RefreshRequest(@Schema(description = "刷新令牌（仅请求体传递，不放 URL）") @NotBlank(message = "refreshToken 不能为空") String refreshToken) {
}