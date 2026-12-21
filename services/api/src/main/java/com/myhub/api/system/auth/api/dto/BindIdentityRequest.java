package com.myhub.api.system.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "绑定登录方式请求（邮箱 / 手机号）")
public record BindIdentityRequest(@Schema(description = "渠道：email / sms") @NotBlank(message = "channel 不能为空") String channel,
		@Schema(description = "目标邮箱或手机号") @NotBlank(message = "target 不能为空") String target,
		@Schema(description = "验证码（scene=bind）") @NotBlank(message = "code 不能为空") String code) {
}