package com.myhub.api.system.auth.api;

import com.myhub.api.config.CoreConfig;
import com.myhub.api.system.auth.api.dto.AuthResponse;
import com.myhub.api.system.auth.api.dto.IdentityResponse;
import com.myhub.api.system.auth.api.dto.ProviderResponse;
import com.myhub.api.system.auth.api.dto.ProvidersResponse;
import com.myhub.api.system.auth.api.dto.SessionResponse;
import com.myhub.api.system.auth.api.dto.TokenResponse;
import com.myhub.api.system.auth.api.dto.UserResponse;
import com.myhub.api.system.auth.application.AuthAppService;
import com.myhub.api.system.auth.application.TokenPair;
import com.myhub.api.system.user.application.UserFacade;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 应用层视图 → API DTO 映射（集中在 api 层，避免污染应用层）。
 */
final class AuthMapper {

	private AuthMapper() {
	}

	static TokenResponse toTokenResponse(TokenPair pair) {
		return new TokenResponse(pair.accessToken(), pair.refreshToken(), pair.expiresInSeconds(), pair.tokenType());
	}

	static UserResponse toUserResponse(AuthAppService.UserView view) {
		return new UserResponse(view.id() == null ? null : String.valueOf(view.id()), view.username(), view.nickname(),
				view.avatarUrl(), view.status(), view.permissions());
	}

	static AuthResponse toAuthResponse(AuthAppService.AuthResult result) {
		return new AuthResponse(toTokenResponse(result.tokens()), toUserResponse(result.user()));
	}

	static ProvidersResponse toProvidersResponse(AuthAppService.ProviderCatalog catalog) {
		List<ProviderResponse> providers = catalog.providers()
			.stream()
			.map(p -> new ProviderResponse(p.code(), p.name(), p.enabled()))
			.toList();
		return new ProvidersResponse(catalog.registerEnabled(), providers);
	}

	static IdentityResponse toIdentityResponse(UserFacade.IdentityView view) {
		return new IdentityResponse(view.id() == null ? null : String.valueOf(view.id()), view.provider(),
				view.displayValue(), toOffset(view.verifiedAt()), toOffset(view.createdAt()));
	}

	static SessionResponse toSessionResponse(AuthAppService.SessionView view) {
		return new SessionResponse(view.clientType(), view.loginType(), view.ip(), view.ua(),
				Instant.ofEpochMilli(view.loginAtEpochMs()).atZone(CoreConfig.ZONE).toOffsetDateTime(), view.current());
	}

	private static OffsetDateTime toOffset(LocalDateTime at) {
		return at == null ? null : at.atZone(CoreConfig.ZONE).toOffsetDateTime();
	}

}