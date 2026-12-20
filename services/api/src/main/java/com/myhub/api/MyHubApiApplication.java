package com.myhub.api;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class MyHubApiApplication {

	public static void main(String[] args) {
		// 全链路统一 Asia/Shanghai（与 JDBC serverTimezone、DATETIME(3) 存储一致）
		TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai"));
		SpringApplication.run(MyHubApiApplication.class, args);
	}

}
