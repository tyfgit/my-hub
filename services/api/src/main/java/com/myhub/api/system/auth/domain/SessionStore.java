package com.myhub.api.system.auth.domain;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * 会话存储（Redis 实现）：access token → 会话；用户 → 各端会话索引（同端只保留最新一个）。
 */
public interface SessionStore {

	/** 保存会话；同用户同端已有旧会话时踢掉旧会话。 */
	void save(SessionInfo session, Duration accessTokenTtl);

	/** 查询会话，命中时滑动续期。 */
	Optional<SessionInfo> find(String accessToken);

	/** 删除单个会话并从用户端索引中移除。 */
	void remove(String accessToken);

	/** 删除用户在指定端的会话（含刷新令牌吊销由调用方处理）。 */
	void removeUserSession(Long userId, String clientType);

	/** 删除用户全部端会话。返回被删除的端类型列表。 */
	List<String> removeAllUserSessions(Long userId);

	/** 列出用户当前各端会话。 */
	List<SessionInfo> listUserSessions(Long userId);

}