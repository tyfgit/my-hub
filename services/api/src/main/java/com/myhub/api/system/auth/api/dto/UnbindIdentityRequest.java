package com.myhub.api.system.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "解绑登录方式请求：邮箱/手机号需提供原渠道验证码（scene=unbind），密码/OAuth 可为空")
public record UnbindIdentityRequest(@Schema(description = "渠道：email / sms（解绑邮箱/手机号时必填）") String channel,
		@Schema(description = "验证码（scene=unbind）") String code) {
}