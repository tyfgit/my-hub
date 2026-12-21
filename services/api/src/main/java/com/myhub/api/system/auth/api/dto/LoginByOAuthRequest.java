package com.myhub.api.system.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "第三方 OAuth 回调登录请求")
public record LoginByOAuthRequest(@Schema(description = "第三方返回的授权码") @NotBlank(message = "code 不能为空") String code,
		@Schema(description = "发起授权时创建的一次性 state") @NotBlank(message = "state 不能为空") String state,
		@Schema(description = "客户端类型：ADMIN / WEB / MOBILE，默认取 state 中记录的值") String clientType) {
}