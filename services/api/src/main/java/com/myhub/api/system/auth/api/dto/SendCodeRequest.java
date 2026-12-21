package com.myhub.api.system.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "发送验证码请求")
public record SendCodeRequest(
		@Schema(description = "渠道：email / sms") @NotBlank(message = "channel 不能为空") String channel,
		@Schema(description = "邮箱地址或手机号") @NotBlank(message = "target 不能为空") @Size(max = 190, message = "target 过长") String target,
		@Schema(description = "场景：login（默认）/ bind / unbind；bind 与 unbind 需已登录并携带 Bearer 令牌") String scene) {
}