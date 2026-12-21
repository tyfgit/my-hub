package com.myhub.api.system.auth.domain;

/**
 * 第三方 OAuth2 客户端抽象（授权地址 + code 换用户资料）。
 */
public interface OAuthClient {

	/** Provider 编码：wechat / qq。 */
	String provider();

	/** 构建授权页 URL（含 state）。 */
	String authorizeUrl(String state, String redirectUri);

	/** 用授权码换取第三方用户资料。 */
	OAuthUserInfo exchange(String code, String redirectUri);

}