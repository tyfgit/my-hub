package com.myhub.api.system.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "OAuth 绑定请求")
public record BindOAuthRequest(@Schema(description = "第三方返回的授权码") String code,
		@Schema(description = "发起绑定时创建的一次性 state") String state) {
}