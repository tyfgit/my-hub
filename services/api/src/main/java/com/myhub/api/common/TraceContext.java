package com.myhub.api.common;

import org.slf4j.MDC;

import java.util.UUID;

/**
 * traceId 上下文：由 TraceIdFilter 写入 MDC，Result 与日志行共享同一个值。
 */
public final class TraceContext {

	public static final String MDC_KEY = "traceId";

	public static final String HEADER = "X-Trace-Id";

	private TraceContext() {
	}

	public static String currentTraceId() {
		return MDC.get(MDC_KEY);
	}

	public static String newTraceId() {
		return UUID.randomUUID().toString().replace("-", "");
	}

}