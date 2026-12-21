package com.myhub.api.system.auth.domain;

/**
 * 验证码发送抽象：logging（dev）/ SMTP 邮件 / 短信网关实现按开关装配。
 */
public interface VerificationCodeSender {

	void send(VerificationChannel channel, String target, VerificationScene scene, String code);

}