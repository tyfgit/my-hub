package com.myhub.api.system.auth.infrastructure.oauth;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.system.auth.application.AuthProperties;
import com.myhub.api.system.auth.domain.OAuthClient;
import com.myhub.api.system.auth.domain.OAuthUserInfo;

import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * 微信开放平台（网站应用扫码登录）OAuth2 客户端：授权页 → code 换 access_token/openid/unionid → 拉取用户资料。
 */
@Component
public class WeChatOAuthClient implements OAuthClient {

	public static final String PROVIDER = "wechat";

	private static final String AUTHORIZE_URL = "https://open.weixin.qq.com/connect/qrconnect";

	private static final String TOKEN_URL = "https://api.weixin.qq.com/sns/oauth2/access_token";

	private static final String USERINFO_URL = "https://api.weixin.qq.com/sns/userinfo";

	private final AuthProperties properties;

	private final JsonMapper jsonMapper;

	private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

	public WeChatOAuthClient(AuthProperties properties, JsonMapper jsonMapper) {
		this.properties = properties;
		this.jsonMapper = jsonMapper;
	}

	@Override
	public String provider() {
		return PROVIDER;
	}

	@Override
	public String authorizeUrl(String state, String redirectUri) {
		AuthProperties.Client client = requireClient();
		String redirect = (redirectUri == null || redirectUri.isBlank()) ? client.getRedirectUri() : redirectUri;
		return AUTHORIZE_URL + "?appid=" + enc(client.getAppId()) + "&redirect_uri=" + enc(redirect)
				+ "&response_type=code&scope=snsapi_login&state=" + enc(state) + "#wechat_redirect";
	}

	@Override
	public OAuthUserInfo exchange(String code, String redirectUri) {
		AuthProperties.Client client = requireClient();
		String tokenUrl = TOKEN_URL + "?appid=" + enc(client.getAppId()) + "&secret=" + enc(client.getAppSecret())
				+ "&code=" + enc(code) + "&grant_type=authorization_code";
		JsonNode token = getJson(tokenUrl);
		String accessToken = text(token, "access_token");
		String openid = text(token, "openid");
		String unionid = text(token, "unionid");
		if (accessToken == null || openid == null) {
			throw new BusinessException(ErrorCode.PROVIDER_DISABLED, "微信授权失败");
		}
		JsonNode info = getJson(USERINFO_URL + "?access_token=" + enc(accessToken) + "&openid=" + enc(openid));
		String nickname = text(info, "nickname");
		String avatar = text(info, "headimgurl");
		if (unionid == null) {
			unionid = text(info, "unionid");
		}
		// 优先 unionid 归一账号；无 unionid 用 openid
		String uid = (unionid != null && !unionid.isBlank()) ? unionid : openid;
		return new OAuthUserInfo(PROVIDER, uid, unionid, nickname == null ? "微信用户" : nickname, avatar);
	}

	private AuthProperties.Client requireClient() {
		AuthProperties.Client client = properties.getOauth().clientOf(PROVIDER);
		if (client == null || isBlank(client.getAppId()) || isBlank(client.getAppSecret())) {
			throw new IllegalStateException("请设置环境变量 HUB_WECHAT_APP_ID / HUB_WECHAT_APP_SECRET");
		}
		return client;
	}

	private JsonNode getJson(String url) {
		try {
			HttpRequest request = HttpRequest.newBuilder(URI.create(url))
				.timeout(Duration.ofSeconds(8))
				.GET()
				.build();
			HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
			if (response.statusCode() < 200 || response.statusCode() >= 300) {
				throw new BusinessException(ErrorCode.PROVIDER_DISABLED, "微信授权服务暂不可用");
			}
			return jsonMapper.readTree(response.body());
		}
		catch (BusinessException ex) {
			throw ex;
		}
		catch (Exception ex) {
			throw new BusinessException(ErrorCode.PROVIDER_DISABLED, "微信授权服务暂不可用");
		}
	}

	private static String text(JsonNode node, String field) {
		if (node == null) {
			return null;
		}
		JsonNode value = node.get(field);
		return value == null || value.isNull() ? null : value.asString();
	}

	private static String enc(String value) {
		return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
	}

	private static boolean isBlank(String value) {
		return value == null || value.isBlank();
	}

}