package com.myhub.api.system.auth.infrastructure.security;

import com.myhub.api.system.auth.application.SessionAuthenticator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

/**
 * Bearer 会话过滤器：读取 Authorization: Bearer <accessToken> → Redis 会话 → 写入 SecurityContext（权限码为 authorities）。
 * 无 token 或会话失效时不直接拒绝，由 Security 入口点对受保护端点返回 401。
 */
@Component
public class BearerTokenFilter extends OncePerRequestFilter {

	private static final Logger log = LoggerFactory.getLogger(BearerTokenFilter.class);

	private static final String BEARER_PREFIX = "Bearer ";

	private final SessionAuthenticator authenticator;

	public BearerTokenFilter(SessionAuthenticator authenticator) {
		this.authenticator = authenticator;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
			throws ServletException, IOException {
		String header = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (header != null && header.startsWith(BEARER_PREFIX)) {
			String token = header.substring(BEARER_PREFIX.length()).trim();
			if (!token.isEmpty()) {
				try {
					authenticator.authenticate(token).ifPresent(user -> {
						List<SimpleGrantedAuthority> authorities = user.permissions()
							.stream()
							.map(SimpleGrantedAuthority::new)
							.toList();
						UsernamePasswordAuthenticationToken authentication = UsernamePasswordAuthenticationToken
							.authenticated(user, null, authorities);
						SecurityContextHolder.getContext().setAuthentication(authentication);
					});
				}
				catch (RuntimeException ex) {
					SecurityContextHolder.clearContext();
					log.warn("bearer authentication failed: {}", ex.getClass().getSimpleName());
				}
			}
		}
		filterChain.doFilter(request, response);
	}

}