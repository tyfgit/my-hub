-- ============================================================================
-- V2026122103__system_auth.sql
-- 认证：刷新令牌 / 登录日志 / 验证码发送日志
-- 访问令牌只存 Redis（短 TTL 会话），刷新令牌存 MySQL 仅保存 SHA-256 摘要
-- ============================================================================

CREATE TABLE sys_refresh_token (
    id          BIGINT UNSIGNED NOT NULL COMMENT '雪花ID',
    user_id     BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
    token_hash  CHAR(64)        NOT NULL COMMENT '刷新令牌 SHA-256 十六进制摘要（不存明文）',
    family_id   CHAR(36)        NOT NULL COMMENT '令牌族ID：一次性轮换，重放检测时吊销整族',
    client_type VARCHAR(16)     NOT NULL COMMENT '客户端类型：ADMIN/WEB/MOBILE',
    ip          VARCHAR(45)     NULL     COMMENT '签发时客户端 IP',
    ua          VARCHAR(512)    NULL     COMMENT '签发时 User-Agent',
    expires_at  DATETIME(3)     NOT NULL COMMENT '过期时间',
    revoked_at  DATETIME(3)     NULL     COMMENT '吊销时间：NULL 表示有效',
    replaced_by BIGINT UNSIGNED NULL     COMMENT '轮换后的新令牌ID',
    created_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    deleted     BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常；删除时写入本行 id',
    PRIMARY KEY (id),
    UNIQUE KEY uk_token_hash (token_hash, deleted),
    KEY idx_user_id (user_id, deleted),
    KEY idx_family_id (family_id),
    KEY idx_expires_at (expires_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '刷新令牌';

CREATE TABLE sys_login_log (
    id              BIGINT UNSIGNED NOT NULL COMMENT '雪花ID',
    user_id         BIGINT UNSIGNED NULL     COMMENT '用户ID：失败且用户不存在时为空',
    username_masked VARCHAR(64)     NOT NULL DEFAULT '' COMMENT '脱敏后的登录标识',
    action          VARCHAR(32)     NOT NULL COMMENT '动作：LOGIN/LOGOUT/REGISTER/REFRESH/CHANGE_PASSWORD/BIND/UNBIND',
    login_type      VARCHAR(32)     NULL     COMMENT '登录方式：password/email-code/sms-code/wechat/qq',
    client_type     VARCHAR(16)     NULL     COMMENT '客户端类型：ADMIN/WEB/MOBILE',
    ip              VARCHAR(45)     NULL     COMMENT '客户端 IP',
    ua              VARCHAR(512)    NULL     COMMENT 'User-Agent',
    result          VARCHAR(16)     NOT NULL COMMENT '结果：SUCCESS/FAILURE',
    failure_code    VARCHAR(16)     NULL     COMMENT '失败错误码（如 A0105）',
    detail          VARCHAR(255)    NULL     COMMENT '备注（不得包含密码/验证码/token 明文）',
    created_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    deleted         TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 已删除',
    PRIMARY KEY (id),
    KEY idx_user_time (user_id, created_at),
    KEY idx_ip_time (ip, created_at),
    KEY idx_created_at (created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '登录/账号审计日志';

CREATE TABLE sys_verify_code_send_log (
    id            BIGINT UNSIGNED NOT NULL COMMENT '雪花ID',
    channel       VARCHAR(16)     NOT NULL COMMENT '渠道：email/sms',
    target_masked VARCHAR(128)    NOT NULL COMMENT '脱敏目标（邮箱/手机号）',
    scene         VARCHAR(32)     NOT NULL COMMENT '场景：LOGIN/REGISTER/BIND',
    provider      VARCHAR(32)     NOT NULL COMMENT '发送通道实现：smtp/aliyun-sms',
    biz_id        VARCHAR(64)     NULL     COMMENT '第三方回执ID',
    result        VARCHAR(16)     NOT NULL COMMENT '结果：SUCCESS/FAILURE',
    ip            VARCHAR(45)     NULL     COMMENT '请求方 IP',
    created_at    DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at    DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    deleted       TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 已删除',
    PRIMARY KEY (id),
    KEY idx_target_time (target_masked, created_at),
    KEY idx_ip_time (ip, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '验证码发送日志';