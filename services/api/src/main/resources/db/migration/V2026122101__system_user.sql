-- ============================================================================
-- V2026122101__system_user.sql
-- 用户与登录身份（账号密码 / 邮箱 / 手机号 / 微信 / QQ 统一建模为 identity）
-- 规范：docs/standards/01-mysql-设计规范.md
--   - InnoDB / utf8mb4_0900_ai_ci / DATETIME(3) / 无物理外键 / 注释齐全
--   - 主键应用侧雪花生成；deleted 逻辑删除（0 正常，删除时写入本行 id 以配合唯一键）
-- ============================================================================

CREATE TABLE sys_user (
    id            BIGINT UNSIGNED NOT NULL COMMENT '雪花ID',
    nickname      VARCHAR(64)     NOT NULL COMMENT '昵称',
    avatar_url    VARCHAR(512)    NULL     COMMENT '头像地址',
    status        TINYINT         NOT NULL DEFAULT 1 COMMENT '状态：1 正常 0 禁用',
    perm_version  BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '权限版本号：权限变更递增，用于会话/缓存失效',
    last_login_at DATETIME(3)     NULL     COMMENT '最后登录时间',
    version       INT             NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    created_at    DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at    DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    deleted       TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 已删除',
    PRIMARY KEY (id),
    KEY idx_status (status),
    KEY idx_created_at (created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户';

CREATE TABLE sys_user_identity (
    id           BIGINT UNSIGNED NOT NULL COMMENT '雪花ID',
    user_id      BIGINT UNSIGNED NOT NULL COMMENT '用户ID（sys_user.id）',
    provider     VARCHAR(16)     NOT NULL COMMENT '登录方式：password/email/phone/wechat/qq',
    provider_uid VARCHAR(128)    NOT NULL COMMENT '渠道内唯一标识：用户名/邮箱/手机号/第三方 openid',
    credential   VARCHAR(255)    NULL     COMMENT '凭证摘要：仅 password 存 Argon2id 哈希，其余为空',
    verified_at  DATETIME(3)     NULL     COMMENT '验证时间（邮箱/手机号验证通过时间）',
    version      INT             NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    created_at   DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at   DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    deleted      BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常；删除时写入本行 id',
    PRIMARY KEY (id),
    UNIQUE KEY uk_provider_uid (provider, provider_uid, deleted),
    KEY idx_user_id (user_id),
    KEY idx_user_provider (user_id, provider, deleted)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户登录身份';