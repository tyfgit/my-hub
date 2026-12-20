package com.myhub.api.common;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.regex.Pattern;

/**
 * 为每个请求建立 traceId（透传合法的 X-Trace-Id 或新生成），写入 MDC 并在响应头返回。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

	private static final Pattern SAFE = Pattern.compile("^[A-Za-z0-9-]{8,64}$");

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
			throws ServletException, IOException {
		String incoming = request.getHeader(TraceContext.HEADER);
		String traceId = (incoming != null && SAFE.matcher(incoming).matches()) ? incoming : TraceContext.newTraceId();
		MDC.put(TraceContext.MDC_KEY, traceId);
		response.setHeader(TraceContext.HEADER, traceId);
		try {
			filterChain.doFilter(request, response);
		}
		finally {
			MDC.remove(TraceContext.MDC_KEY);
		}
	}

}