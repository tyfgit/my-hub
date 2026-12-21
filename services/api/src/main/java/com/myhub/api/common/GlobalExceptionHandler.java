package com.myhub.api.common;

import jakarta.validation.ConstraintViolationException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全局异常处理：业务异常 → 对应 HTTP 状态 + Result；未知异常只返回通用文案，堆栈只进服务端日志（带 traceId）。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler(RateLimitException.class)
	public ResponseEntity<Result<Void>> handleRateLimit(RateLimitException ex) {
		ErrorCode ec = ex.errorCode();
		return ResponseEntity.status(ec.httpStatus())
			.header("Retry-After", String.valueOf(ex.retryAfterSeconds()))
			.body(Result.fail(ec, ex.getMessage()));
	}

	@ExceptionHandler(BusinessException.class)
	public ResponseEntity<Result<Void>> handleBusiness(BusinessException ex) {
		ErrorCode ec = ex.errorCode();
		return ResponseEntity.status(ec.httpStatus()).body(Result.fail(ec, ex.getMessage()));
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<Result<Void>> handleBodyValidation(MethodArgumentNotValidException ex) {
		FieldError first = ex.getBindingResult().getFieldError();
		String message = first != null ? first.getDefaultMessage() : ErrorCode.BAD_REQUEST.defaultMessage();
		return ResponseEntity.badRequest().body(Result.fail(ErrorCode.BAD_REQUEST, message));
	}

	@ExceptionHandler(HandlerMethodValidationException.class)
	public ResponseEntity<Result<Void>> handleMethodValidation(HandlerMethodValidationException ex) {
		return ResponseEntity.badRequest().body(Result.fail(ErrorCode.BAD_REQUEST, ErrorCode.BAD_REQUEST.defaultMessage()));
	}

	@ExceptionHandler(ConstraintViolationException.class)
	public ResponseEntity<Result<Void>> handleConstraint(ConstraintViolationException ex) {
		String message = ex.getConstraintViolations().stream().findFirst()
			.map(v -> v.getMessage())
			.orElse(ErrorCode.BAD_REQUEST.defaultMessage());
		return ResponseEntity.badRequest().body(Result.fail(ErrorCode.BAD_REQUEST, message));
	}

	@ExceptionHandler({ HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
			MethodArgumentTypeMismatchException.class })
	public ResponseEntity<Result<Void>> handleBadRequest(Exception ex) {
		return ResponseEntity.badRequest().body(Result.fail(ErrorCode.BAD_REQUEST));
	}

	@ExceptionHandler(HttpRequestMethodNotSupportedException.class)
	public ResponseEntity<Result<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
		return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
			.body(Result.fail(ErrorCode.BAD_REQUEST, "请求方法不支持"));
	}

	@ExceptionHandler(NoResourceFoundException.class)
	public ResponseEntity<Result<Void>> handleNoResource(NoResourceFoundException ex) {
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Result.fail(ErrorCode.NOT_FOUND, "接口不存在"));
	}

	@ExceptionHandler(AccessDeniedException.class)
	public ResponseEntity<Result<Void>> handleAccessDenied(AccessDeniedException ex) {
		return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Result.fail(ErrorCode.FORBIDDEN));
	}

	@ExceptionHandler(AuthenticationException.class)
	public ResponseEntity<Result<Void>> handleAuthentication(AuthenticationException ex) {
		return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Result.fail(ErrorCode.UNAUTHENTICATED));
	}

	@ExceptionHandler(DataIntegrityViolationException.class)
	public ResponseEntity<Result<Void>> handleDataIntegrity(DataIntegrityViolationException ex) {
		log.warn("data integrity violation: {}", ex.getMostSpecificCause().getClass().getSimpleName());
		return ResponseEntity.status(HttpStatus.CONFLICT).body(Result.fail(ErrorCode.BAD_REQUEST, "数据冲突，请刷新后重试"));
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<Result<Void>> handleUnknown(Exception ex) {
		log.error("unhandled exception", ex);
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Result.fail(ErrorCode.INTERNAL_ERROR));
	}

}