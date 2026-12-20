package com.myhub.api.web;

import com.myhub.api.common.Result;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 存活探测（非业务接口）。
 */
@RestController
@RequestMapping("/api")
public class PingController {

	@GetMapping("/ping")
	public Result<Map<String, Object>> ping() {
		return Result.ok(Map.of("status", "ok", "app", "my-hub-api"));
	}

}