package com.myhub.api.system.auth.infrastructure.verification;

import com.myhub.api.common.MaskingUtils;
import com.myhub.api.system.auth.application.AuthProperties;
import com.myhub.api.system.auth.domain.VerificationChannel;
import com.myhub.api.system.auth.domain.VerificationCodeSender;
import com.myhub.api.system.auth.domain.VerificationScene;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/**
 * 验证码发送路由：mode=log 仅写日志（dev/测试，绝不用于生产）；mode=live 时邮箱走 SMTP、短信走 HTTP 网关。
 */
@Component
public class RoutingVerificationCodeSender implements VerificationCodeSender {

	private static final Logger log = LoggerFactory.getLogger(RoutingVerificationCodeSender.class);

	private final AuthProperties properties;

	private final ObjectProvider<JavaMailSender> mailSenderProvider;

	private final JsonMapper jsonMapper;

	private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

	public RoutingVerificationCodeSender(AuthProperties properties, ObjectProvider<JavaMailSender> mailSenderProvider,
			JsonMapper jsonMapper) {
		this.properties = properties;
		this.mailSenderProvider = mailSenderProvider;
		this.jsonMapper = jsonMapper;
	}

	@Override
	public void send(VerificationChannel channel, String target, VerificationScene scene, String code) {
		if (!properties.getVerification().isLive()) {
			log.info("dev verification code [channel={} scene={} target={}] code={}", channel.code(), scene.code(),
					mask(channel, target), code);
			return;
		}
		if (channel == VerificationChannel.EMAIL) {
			sendMail(target, scene, code);
		}
		else {
			sendSms(target, scene, code);
		}
	}

	private void sendMail(String target, VerificationScene scene, String code) {
		JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
		if (mailSender == null) {
			throw new IllegalStateException("请设置环境变量 HUB_MAIL_HOST / HUB_MAIL_USERNAME / HUB_MAIL_PASSWORD / HUB_MAIL_FROM");
		}
		String from = properties.getVerification().getMailFrom();
		SimpleMailMessage message = new SimpleMailMessage();
		message.setFrom(from);
		message.setTo(target);
		message.setSubject("my-hub 验证码");
		message.setText("您的验证码是 " + code + "，5 分钟内有效（" + scene.code() + "）。如非本人操作请忽略。");
		mailSender.send(message);
	}

	private void sendSms(String target, VerificationScene scene, String code) {
		AuthProperties.Verification config = properties.getVerification();
		try {
			String body = jsonMapper.writeValueAsString(Map.of("phone", target, "code", code, "scene", scene.code()));
			HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(config.getSmsGatewayUrl()))
				.timeout(Duration.ofSeconds(8))
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(body));
			if (config.getSmsGatewayToken() != null && !config.getSmsGatewayToken().isBlank()) {
				builder.header("Authorization", "Bearer " + config.getSmsGatewayToken());
			}
			HttpResponse<String> response = httpClient.send(builder.build(),
					HttpResponse.BodyHandlers.ofString());
			if (response.statusCode() < 200 || response.statusCode() >= 300) {
				throw new IllegalStateException("短信网关返回异常状态 " + response.statusCode());
			}
		}
		catch (IllegalStateException ex) {
			throw ex;
		}
		catch (Exception ex) {
			throw new IllegalStateException("短信发送失败：" + ex.getClass().getSimpleName());
		}
	}

	private static String mask(VerificationChannel channel, String target) {
		return channel == VerificationChannel.EMAIL ? MaskingUtils.maskEmail(target) : MaskingUtils.maskPhone(target);
	}

}