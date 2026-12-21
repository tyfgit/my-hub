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
 * QQ 互联 OAuth2 客户端：授权页 → code 换 access_token → 取 openid → 拉取用户资料。
 */
@Component
public class QqOAuthClient implements OAuthClient {

	public static final String PROVIDER = "qq";

	private static final String AUTHORIZE_URL = "https://graph.qq.com/oauth2.0/authorize";

	private static final String TOKEN_URL = "https://graph.qq.com/oauth2.0/token";

	private static final String ME_URL = "https://graph.qq.com/oauth2.0/me";

	private static final String USERINFO_URL = "https://graph.qq.com/user/get_user_info";

	private final AuthProperties properties;

	private final JsonMapper jsonMapper;

	private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

	public QqOAuthClient(AuthProperties properties, JsonMapper jsonMapper) {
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
		return AUTHORIZE_URL + "?response_type=code&client_id=" + enc(client.getAppId()) + "&redirect_uri="
				+ enc(redirect) + "&state=" + enc(state) + "&scope=get_user_info";
	}

	@Override
	public OAuthUserInfo exchange(String code, String redirectUri) {
		AuthProperties.Client client = requireClient();
		String redirect = (redirectUri == null || redirectUri.isBlank()) ? client.getRedirectUri() : redirectUri;
		String tokenUrl = TOKEN_URL + "?grant_type=authorization_code&client_id=" + enc(client.getAppId())
				+ "&client_secret=" + enc(client.getAppSecret()) + "&code=" + enc(code) + "&redirect_uri="
				+ enc(redirect) + "&fmt=json";
		JsonNode token = getJson(tokenUrl);
		String accessToken = text(token, "access_token");
		if (accessToken == null) {
			throw new BusinessException(ErrorCode.PROVIDER_DISABLED, "QQ 授权失败");
		}
		JsonNode me = getJson(ME_URL + "?access_token=" + enc(accessToken) + "&fmt=json");
		String openid = text(me, "openid");
		if (openid == null) {
			throw new BusinessException(ErrorCode.PROVIDER_DISABLED, "QQ 授权失败");
		}
		JsonNode info = getJson(USERINFO_URL + "?access_token=" + enc(accessToken) + "&oauth_consumer_key="
				+ enc(client.getAppId()) + "&openid=" + enc(openid));
		String nickname = text(info, "nickname");
		String avatar = text(info, "figureurl_qq_2");
		if (avatar == null) {
			avatar = text(info, "figureurl_qq_1");
		}
		return new OAuthUserInfo(PROVIDER, openid, null, nickname == null ? "QQ用户" : nickname, avatar);
	}

	private AuthProperties.Client requireClient() {
		AuthProperties.Client client = properties.getOauth().clientOf(PROVIDER);
		if (client == null || isBlank(client.getAppId()) || isBlank(client.getAppSecret())) {
			throw new IllegalStateException("请设置环境变量 HUB_QQ_APP_ID / HUB_QQ_APP_SECRET");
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
				throw new BusinessException(ErrorCode.PROVIDER_DISABLED, "QQ 授权服务暂不可用");
			}
			return jsonMapper.readTree(stripJsonp(response.body()));
		}
		catch (BusinessException ex) {
			throw ex;
		}
		catch (Exception ex) {
			throw new BusinessException(ErrorCode.PROVIDER_DISABLED, "QQ 授权服务暂不可用");
		}
	}

	/** QQ 的 /me 接口可能返回 JSONP：callback( {...} ); 只保留 JSON 主体。 */
	private static String stripJsonp(String body) {
		String trimmed = body == null ? "" : body.trim();
		int start = trimmed.indexOf('{');
		int end = trimmed.lastIndexOf('}');
		if (start >= 0 && end > start) {
			return trimmed.substring(start, end + 1);
		}
		return trimmed;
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