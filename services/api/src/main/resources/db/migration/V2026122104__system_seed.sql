-- ============================================================================
-- V2026122104__system_seed.sql
-- 内置角色与权限种子：SUPER_ADMIN（id=1）拥有全部权限；权限树供后续角色授权与管理页使用
-- ============================================================================

INSERT INTO sys_role (id, code, name, data_scope, builtin, status, remark, version, deleted)
VALUES (1, 'SUPER_ADMIN', '超级管理员', 1, 1, 0, '内置角色：拥有全部权限，不可删除/停用/改编码', 0, 0);

INSERT INTO sys_permission (id, parent_id, type, code, name, path, component, icon, sort, status, version, deleted)
VALUES
  (1,    0,    'MENU',   'system',                     '系统管理',     '/system',           NULL,                       'settings',    10, 0, 0, 0),
  (1001, 1,    'MENU',   'system:user:menu',           '用户管理',     '/system/users',     'system/user/index',        'users',       1,  0, 0, 0),
  (1011, 1001, 'BUTTON', 'system:user:list',           '查询用户',     NULL, NULL, NULL, 1, 0, 0, 0),
  (1012, 1001, 'BUTTON', 'system:user:create',         '创建用户',     NULL, NULL, NULL, 2, 0, 0, 0),
  (1013, 1001, 'BUTTON', 'system:user:update',         '编辑/启停用户', NULL, NULL, NULL, 3, 0, 0, 0),
  (1014, 1001, 'BUTTON', 'system:user:delete',         '删除用户',     NULL, NULL, NULL, 4, 0, 0, 0),
  (1015, 1001, 'BUTTON', 'system:user:kick',           '强制下线',     NULL, NULL, NULL, 5, 0, 0, 0),

  (1002, 1,    'MENU',   'system:role:menu',           '角色管理',     '/system/roles',     'system/role/index',        'shield',      2,  0, 0, 0),
  (1021, 1002, 'BUTTON', 'system:role:list',           '查询角色',     NULL, NULL, NULL, 1, 0, 0, 0),
  (1022, 1002, 'BUTTON', 'system:role:create',         '创建角色',     NULL, NULL, NULL, 2, 0, 0, 0),
  (1023, 1002, 'BUTTON', 'system:role:update',         '编辑角色',     NULL, NULL, NULL, 3, 0, 0, 0),
  (1024, 1002, 'BUTTON', 'system:role:delete',         '删除角色',     NULL, NULL, NULL, 4, 0, 0, 0),
  (1025, 1002, 'BUTTON', 'system:role:assign',         '角色授权',     NULL, NULL, NULL, 5, 0, 0, 0),

  (1003, 1,    'MENU',   'system:permission:menu',     '权限菜单',     '/system/permissions', 'system/permission/index', 'key-round',  3,  0, 0, 0),
  (1031, 1003, 'BUTTON', 'system:permission:list',     '查询权限',     NULL, NULL, NULL, 1, 0, 0, 0),
  (1032, 1003, 'BUTTON', 'system:permission:create',   '创建权限',     NULL, NULL, NULL, 2, 0, 0, 0),
  (1033, 1003, 'BUTTON', 'system:permission:update',   '编辑权限',     NULL, NULL, NULL, 3, 0, 0, 0),
  (1034, 1003, 'BUTTON', 'system:permission:delete',   '删除权限',     NULL, NULL, NULL, 4, 0, 0, 0),

  (1004, 1,    'MENU',   'system:log:menu',            '登录日志',     '/system/login-logs', 'system/log/index',        'scroll-text', 4,  0, 0, 0),
  (1041, 1004, 'BUTTON', 'system:log:list',            '查询登录日志', NULL, NULL, NULL, 1, 0, 0, 0);

-- 内置超级管理员角色全量授权（固定关联 ID = 100000 + permission_id，保证脚本幂等可追踪）
INSERT INTO sys_role_permission (id, role_id, permission_id, created_at, deleted)
SELECT 100000 + p.id, 1, p.id, NOW(3), 0
FROM sys_permission p
WHERE p.deleted = 0;