package com.myhub.api.system.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "验证码登录请求")
public record LoginByCodeRequest(@Schema(description = "渠道：email / sms") @NotBlank(message = "channel 不能为空") String channel,
		@Schema(description = "邮箱地址或手机号") @NotBlank(message = "target 不能为空") String target,
		@Schema(description = "6 位验证码") @NotBlank(message = "code 不能为空") String code,
		@Schema(description = "客户端类型：ADMIN / WEB / MOBILE，默认 WEB") String clientType) {
}