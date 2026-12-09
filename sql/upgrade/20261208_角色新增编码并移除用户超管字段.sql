-- =====================================================================
-- 角色新增编码 code 并移除用户表 is_admin 增量脚本（eladmin-mp / eladmin-jpa 通用）
-- 变更说明：
--   1. 在 sys_role 表 `name` 列后新增 `code` 字段（varchar(64) NOT NULL），添加唯一索引 `uniq_code`；
--   2. 默认将 role_id = 1 设为内置超级管理员角色（code = 'super_admin'，data_scope = 'ALL'），
--      role_id = 2 回填编码 'user'，其余存量无编码角色回填 'role_<id>'；
--   3. 将原 sys_user.is_admin = b'1' 的用户自动补齐绑定到 `super_admin` 角色，防止升级后丢失超管权限；
--   4. 删除 sys_user 表的 `is_admin` 字段；
--   5. 执行完成后请清理 Redis 缓存（role::*、menu::*、user::*）并让已登录用户重新登录。
-- =====================================================================

-- ----------------------------
-- 1. sys_role 新增 code 字段（先允许 NULL，回填完成后再改为 NOT NULL）
-- ----------------------------
ALTER TABLE `sys_role`
  ADD COLUMN `code` varchar(64) DEFAULT NULL COMMENT '角色编码' AFTER `name`;

-- ----------------------------
-- 2. 回填默认角色及存量角色编码
-- ----------------------------
UPDATE `sys_role`
SET `code` = 'super_admin',
    `name` = CASE WHEN `name` = '管理员' THEN '超级管理员' ELSE `name` END,
    `data_scope` = 'ALL',
    `description` = CASE
      WHEN `description` IS NULL OR `description` IN ('', '-') THEN '系统内置超级管理员，拥有全部权限与数据范围'
      ELSE `description`
    END
WHERE `role_id` = 1
  AND (`code` IS NULL OR `code` = '');

UPDATE `sys_role`
SET `code` = 'user',
    `description` = CASE
      WHEN `description` IS NULL OR `description` IN ('', '-') THEN '普通业务用户，默认仅本部门数据范围'
      ELSE `description`
    END
WHERE `role_id` = 2
  AND (`code` IS NULL OR `code` = '')
  AND NOT EXISTS (
    SELECT 1 FROM (SELECT 1 FROM `sys_role` WHERE `code` = 'user') t
  );

UPDATE `sys_role`
SET `code` = CONCAT('role_', `role_id`)
WHERE `code` IS NULL OR `code` = '';

-- 若原库不含 role_id = 1 且无 super_admin 角色，则补充创建内置超级管理员角色
INSERT INTO `sys_role` (`name`, `code`, `data_scope`, `assignable_role_ids`, `description`, `create_by`, `update_by`, `create_time`, `update_time`)
SELECT '超级管理员', 'super_admin', 'ALL', NULL, '系统内置超级管理员，拥有全部权限与数据范围', 'admin', 'admin', NOW(), NOW()
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM `sys_role` WHERE `code` = 'super_admin'
);

-- ----------------------------
-- 3. 约束 sys_role.code 非空且全局唯一
-- ----------------------------
ALTER TABLE `sys_role`
  MODIFY COLUMN `code` varchar(64) NOT NULL COMMENT '角色编码',
  ADD UNIQUE KEY `uniq_code` (`code`);

-- ----------------------------
-- 4. 迁移原 is_admin = 1 的用户绑定到 super_admin 角色
-- ----------------------------
INSERT INTO `sys_users_roles` (`user_id`, `role_id`)
SELECT u.`user_id`, r.`role_id`
FROM `sys_user` u
JOIN `sys_role` r ON r.`code` = 'super_admin'
WHERE u.`is_admin` = b'1'
  AND NOT EXISTS (
    SELECT 1 FROM `sys_users_roles` ur
    WHERE ur.`user_id` = u.`user_id`
      AND ur.`role_id` = r.`role_id`
  );

-- ----------------------------
-- 5. 移除 sys_user.is_admin 字段
-- ----------------------------
ALTER TABLE `sys_user`
  DROP COLUMN `is_admin`;
