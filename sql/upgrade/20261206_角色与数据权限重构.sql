-- =====================================================================
-- 角色权限与数据范围重构一键升级脚本（eladmin-mp / eladmin-jpa 通用）
-- 适用对象：重构前的存量库（含 sys_role.level 与中文 data_scope）
-- 变更说明：
--   1. 将 sys_role.data_scope 历史中文值转换为 5 档标准编码（ALL/DEPT_AND_CHILD/DEPT/CUSTOM/SELF）；
--   2. 清理非 CUSTOM 角色在 sys_roles_depts 中的历史脏关联，保留 CUSTOM 角色自定义部门配置；
--   3. 调整 sys_role 表结构：规范 data_scope 字段、新增 assignable_role_ids、移除 level 列与索引；
--   4. 幂等新增 user:assignRole、user:resetPwd（挂用户管理 pid=2）及 database:execute（挂数据库管理 pid=98），
--      同步补齐管理员角色关联并重算父菜单 sub_count；
--   5. 统一 sys_users_jobs 字符集为 utf8mb4、修正 sys_log.log_type 注释、清理 code_column 中残留的 sys_role.level；
--   6. 执行完成后请清理 Redis 缓存（role::*、user::*、menu::*、dept::*、data::*）并重启后端。
-- =====================================================================

-- ----------------------------
-- 1. 转换 sys_role.data_scope 历史枚举为标准编码
-- ----------------------------
UPDATE `sys_role`
SET `data_scope` = CASE
  WHEN `data_scope` IN ('全部', 'ALL') THEN 'ALL'
  WHEN `data_scope` IN ('本级及以下', '本部门及以下', 'DEPT_AND_CHILD') THEN 'DEPT_AND_CHILD'
  WHEN `data_scope` IN ('本级', '仅本部门', 'DEPT') THEN 'DEPT'
  WHEN `data_scope` IN ('自定义', 'CUSTOM') THEN 'CUSTOM'
  WHEN `data_scope` IN ('仅本人', 'SELF') THEN 'SELF'
  ELSE 'DEPT'
END;

-- ----------------------------
-- 2. 清理非 CUSTOM 角色在 sys_roles_depts 中的无效部门关联
-- ----------------------------
DELETE rd
FROM `sys_roles_depts` rd
INNER JOIN `sys_role` r ON rd.`role_id` = r.`role_id`
WHERE r.`data_scope` <> 'CUSTOM';

-- ----------------------------
-- 3. 调整 sys_role 与 sys_roles_depts 表结构
--    说明：DROP COLUMN `level` 会自动删除仅基于 level 的单列索引 idx_level
-- ----------------------------
ALTER TABLE `sys_role`
  MODIFY COLUMN `data_scope` varchar(32) NOT NULL DEFAULT 'DEPT' COMMENT '数据范围：ALL/DEPT_AND_CHILD/DEPT/CUSTOM/SELF' AFTER `name`,
  ADD COLUMN `assignable_role_ids` varchar(1000) DEFAULT NULL COMMENT '可分配目标角色ID列表（逗号分隔）' AFTER `data_scope`,
  DROP COLUMN `level`;

ALTER TABLE `sys_roles_depts`
  COMMENT = '角色自定义数据权限部门关联';

-- ----------------------------
-- 4. 幂等补充独立按钮权限（user:assignRole / user:resetPwd / database:execute）
-- ----------------------------
INSERT INTO `sys_menu` (`pid`, `sub_count`, `type`, `title`, `name`, `component`, `menu_sort`, `icon`, `path`, `i_frame`, `cache`, `hidden`, `permission`, `create_by`, `update_by`, `create_time`, `update_time`)
SELECT 2, 0, 2, '用户分配角色', NULL, '', 5, '', '', b'0', b'0', b'0', 'user:assignRole', 'admin', 'admin', NOW(), NOW()
FROM DUAL
WHERE EXISTS (SELECT 1 FROM `sys_menu` WHERE `menu_id` = 2)
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'user:assignRole');

INSERT INTO `sys_menu` (`pid`, `sub_count`, `type`, `title`, `name`, `component`, `menu_sort`, `icon`, `path`, `i_frame`, `cache`, `hidden`, `permission`, `create_by`, `update_by`, `create_time`, `update_time`)
SELECT 2, 0, 2, '用户重置密码', NULL, '', 6, '', '', b'0', b'0', b'0', 'user:resetPwd', 'admin', 'admin', NOW(), NOW()
FROM DUAL
WHERE EXISTS (SELECT 1 FROM `sys_menu` WHERE `menu_id` = 2)
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'user:resetPwd');

INSERT INTO `sys_menu` (`pid`, `sub_count`, `type`, `title`, `name`, `component`, `menu_sort`, `icon`, `path`, `i_frame`, `cache`, `hidden`, `permission`, `create_by`, `update_by`, `create_time`, `update_time`)
SELECT 98, 0, 2, '执行 SQL 脚本', NULL, '', 999, '', '', b'0', b'0', b'0', 'database:execute', 'admin', 'admin', NOW(), NOW()
FROM DUAL
WHERE EXISTS (SELECT 1 FROM `sys_menu` WHERE `menu_id` = 98)
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'database:execute');

-- 为默认管理员角色（role_id=1）补充上述按钮授权（排除已存在绑定，避免触发主键冲突 Warning）
INSERT INTO `sys_roles_menus` (`menu_id`, `role_id`)
SELECT m.`menu_id`, 1
FROM `sys_menu` m
WHERE m.`permission` IN ('user:assignRole', 'user:resetPwd', 'database:execute')
  AND EXISTS (SELECT 1 FROM `sys_role` WHERE `role_id` = 1)
  AND NOT EXISTS (
    SELECT 1 FROM `sys_roles_menus` rm
    WHERE rm.`menu_id` = m.`menu_id` AND rm.`role_id` = 1
  );

-- 校正父菜单 sub_count（使用派生表避免 MySQL Error 1093）
UPDATE `sys_menu`
SET `sub_count` = (
  SELECT `cnt` FROM (SELECT COUNT(*) AS `cnt` FROM `sys_menu` WHERE `pid` = 2) t
)
WHERE `menu_id` = 2;

UPDATE `sys_menu`
SET `sub_count` = (
  SELECT `cnt` FROM (SELECT COUNT(*) AS `cnt` FROM `sys_menu` WHERE `pid` = 98) t
)
WHERE `menu_id` = 98;

-- ----------------------------
-- 5. 存量表字符集、注释与代码生成器缓存清理
-- ----------------------------
ALTER TABLE `sys_users_jobs`
  CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;

ALTER TABLE `sys_log`
  MODIFY COLUMN `log_type` varchar(10) NOT NULL COMMENT '日志类型：INFO/ERROR';

DELETE FROM `code_column`
WHERE `table_name` = 'sys_role'
  AND `column_name` = 'level';
