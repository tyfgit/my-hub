-- ============================================================================
-- V2026122102__system_rbac.sql
-- RBAC：角色 / 权限（菜单-按钮-接口）/ 用户角色 / 角色权限
-- 关联表无业务属性，物理删除即可，但仍保留 deleted 字段以统一软删约定与唯一键约束
-- ============================================================================

CREATE TABLE sys_role (
    id          BIGINT UNSIGNED NOT NULL COMMENT '雪花ID（内置角色为小整数）',
    code        VARCHAR(64)     NOT NULL COMMENT '角色编码，如 SUPER_ADMIN',
    name        VARCHAR(64)     NOT NULL COMMENT '角色名称',
    data_scope  TINYINT         NOT NULL DEFAULT 1 COMMENT '数据范围：1 全部 2 本部门 3 本人（预留）',
    builtin     TINYINT         NOT NULL DEFAULT 0 COMMENT '是否内置：1 是（不可删改） 0 否',
    status      TINYINT         NOT NULL DEFAULT 1 COMMENT '状态：1 启用 0 停用',
    remark      VARCHAR(255)    NULL     COMMENT '备注',
    version     INT             NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    created_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    deleted     BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常；删除时写入本行 id',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_code (code, deleted),
    KEY idx_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '角色';

CREATE TABLE sys_permission (
    id          BIGINT UNSIGNED NOT NULL COMMENT '雪花ID（内置权限为固定整数）',
    parent_id   BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '父级ID：0 为根',
    type        VARCHAR(8)      NOT NULL COMMENT '类型：MENU 菜单 / BUTTON 按钮 / API 接口',
    code        VARCHAR(64)     NOT NULL COMMENT '权限编码，如 system:user:create',
    name        VARCHAR(64)     NOT NULL COMMENT '名称',
    path        VARCHAR(255)    NULL     COMMENT '前端路由路径（MENU）',
    component   VARCHAR(128)    NULL     COMMENT '前端组件标识（MENU）',
    icon        VARCHAR(64)     NULL     COMMENT '图标标识（MENU）',
    sort        INT             NOT NULL DEFAULT 0 COMMENT '同级排序，升序',
    status      TINYINT         NOT NULL DEFAULT 1 COMMENT '状态：1 启用 0 停用',
    version     INT             NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    created_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    deleted     BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常；删除时写入本行 id',
    PRIMARY KEY (id),
    UNIQUE KEY uk_permission_code (code, deleted),
    KEY idx_parent_id (parent_id, sort)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '权限（菜单/按钮/接口）';

CREATE TABLE sys_user_role (
    id         BIGINT UNSIGNED NOT NULL COMMENT '雪花ID',
    user_id    BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
    role_id    BIGINT UNSIGNED NOT NULL COMMENT '角色ID',
    created_at DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    deleted    BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常；删除时写入本行 id',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_role (user_id, role_id, deleted),
    KEY idx_role_id (role_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户-角色关联';

CREATE TABLE sys_role_permission (
    id            BIGINT UNSIGNED NOT NULL COMMENT '雪花ID',
    role_id       BIGINT UNSIGNED NOT NULL COMMENT '角色ID',
    permission_id BIGINT UNSIGNED NOT NULL COMMENT '权限ID',
    created_at    DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    deleted       BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常；删除时写入本行 id',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_permission (role_id, permission_id, deleted),
    KEY idx_permission_id (permission_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '角色-权限关联';