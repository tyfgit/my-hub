package com.myhub.api.system.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "登录方式清单")
public record ProvidersResponse(@Schema(description = "是否开放注册") boolean registerEnabled,
		@Schema(description = "登录方式列表（前端只渲染 enabled=true 的入口）") List<ProviderResponse> providers) {
}