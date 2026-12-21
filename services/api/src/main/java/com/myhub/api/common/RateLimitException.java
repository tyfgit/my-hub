package com.myhub.api.common;

/**
 * 限流/锁定异常：除业务错误码外携带建议的 Retry-After 秒数，全局异常处理器会写入响应头。
 */
public class RateLimitException extends BusinessException {

	private final long retryAfterSeconds;

	public RateLimitException(ErrorCode errorCode, long retryAfterSeconds) {
		super(errorCode);
		this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
	}

	public RateLimitException(ErrorCode errorCode, String message, long retryAfterSeconds) {
		super(errorCode, message);
		this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
	}

	public long retryAfterSeconds() {
		return retryAfterSeconds;
	}

}