package com.myhub.api.system.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "登录方式")
public record ProviderResponse(@Schema(description = "方式编码：password/email-code/sms-code/wechat/qq") String code,
		@Schema(description = "展示名称") String name, @Schema(description = "是否启用") boolean enabled) {
}