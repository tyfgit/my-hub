package com.myhub.api.system.auth.domain;

/**
 * 第三方 OAuth 用户资料（微信 / QQ）。
 */
public record OAuthUserInfo(String provider, String providerUid, String unionId, String nickname, String avatarUrl) {
}