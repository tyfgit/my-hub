package com.myhub.api.common;

import org.slf4j.MDC;

/**
 * 统一响应包：{ code, message, data, traceId }。成功 code 固定为 "0"。
 */
public record Result<T>(String code, String message, T data, String traceId) {

	public static final String SUCCESS_CODE = "0";

	public static <T> Result<T> ok(T data) {
		return new Result<>(SUCCESS_CODE, "成功", data, TraceContext.currentTraceId());
	}

	public static Result<Void> ok() {
		return ok(null);
	}

	public static <T> Result<T> fail(ErrorCode errorCode, String message) {
		return new Result<>(errorCode.code(), message == null ? errorCode.defaultMessage() : message, null,
				TraceContext.currentTraceId());
	}

	public static <T> Result<T> fail(ErrorCode errorCode) {
		return fail(errorCode, null);
	}

}