package com.myhub.api.system.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;

@Schema(description = "绑定方式（展示值已脱敏）")
public record IdentityResponse(@Schema(description = "绑定 ID（字符串化）") String id,
		@Schema(description = "provider：password/email/phone/wechat/qq") String provider,
		@Schema(description = "脱敏后的展示值") String displayValue,
		@Schema(description = "验证时间") OffsetDateTime verifiedAt, @Schema(description = "绑定时间") OffsetDateTime createdAt) {
}