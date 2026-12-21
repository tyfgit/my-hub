package com.myhub.api.system.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;

@Schema(description = "登录会话（不含令牌）")
public record SessionResponse(@Schema(description = "客户端类型：ADMIN/WEB/MOBILE") String clientType,
		@Schema(description = "登录方式") String loginType, @Schema(description = "登录 IP") String ip,
		@Schema(description = "User-Agent") String ua, @Schema(description = "登录时间") OffsetDateTime loginAt,
		@Schema(description = "是否为当前会话") boolean current) {
}