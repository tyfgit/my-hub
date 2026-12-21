package com.myhub.api.system.auth.domain;

/**
 * OAuth state 载荷：防 CSRF；绑定场景记录绑定目标用户。
 */
public record OAuthState(String provider, String clientType, String redirectUri, String scene, Long bindUserId) {

	public static final String SCENE_LOGIN = "login";

	public static final String SCENE_BIND = "bind";

}