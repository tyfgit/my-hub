package com.myhub.api.system.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "OAuth 授权地址")
public record OAuthAuthorizeUrlResponse(@Schema(description = "provider：wechat / qq") String provider,
		@Schema(description = "跳转授权页的完整 URL") String url, @Schema(description = "一次性 state（5 分钟有效）") String state) {
}