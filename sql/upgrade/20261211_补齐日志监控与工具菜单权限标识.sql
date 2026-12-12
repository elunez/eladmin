-- 补齐操作日志、异常日志、在线用户、代码生成、邮件工具、支付宝工具及存储按钮菜单权限标识（幂等可重复执行）
-- 注意：在存量库执行完毕后，请清理 Redis 中 user-login-cache:*、role::*、menu::*、user::* 缓存（或在角色管理中重新保存对应角色），重启新版后端并重新登录

-- 1. 补齐已有菜单缺失的权限标识（仅在 permission 为空时更新，避免覆盖自定义配置）
UPDATE `sys_menu`
SET `permission` = 'log:list'
WHERE `component` = 'monitor/log/index'
  AND (`permission` IS NULL OR TRIM(`permission`) = '');

UPDATE `sys_menu`
SET `permission` = 'errorLog:list'
WHERE `component` = 'monitor/log/errorLog'
  AND (`permission` IS NULL OR TRIM(`permission`) = '');

UPDATE `sys_menu`
SET `permission` = 'online:list'
WHERE `component` = 'monitor/online/index'
  AND (`permission` IS NULL OR TRIM(`permission`) = '');

UPDATE `sys_menu`
SET `permission` = 'generator:manage'
WHERE `component` = 'generator/index'
  AND (`permission` IS NULL OR TRIM(`permission`) = '');

UPDATE `sys_menu`
SET `permission` = 'email:manage'
WHERE `component` = 'tools/email/index'
  AND (`permission` IS NULL OR TRIM(`permission`) = '');

UPDATE `sys_menu`
SET `permission` = 'alipay:manage'
WHERE `component` = 'tools/aliPay/index'
  AND (`permission` IS NULL OR TRIM(`permission`) = '');

-- 2. 幂等补充操作日志清空、异常日志清空、在线用户强退及存储管理缺失按钮
INSERT INTO `sys_menu` (
  `pid`, `sub_count`, `type`, `title`, `name`, `component`,
  `menu_sort`, `icon`, `path`, `i_frame`, `cache`, `hidden`,
  `permission`, `create_by`, `update_by`, `create_time`, `update_time`
)
SELECT
  `menu_id`, 0, 2, '操作日志清空', NULL, '',
  2, '', '', b'0', b'0', b'0',
  'log:del', 'admin', 'admin', NOW(), NOW()
FROM `sys_menu`
WHERE `component` = 'monitor/log/index'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'log:del');

INSERT INTO `sys_menu` (
  `pid`, `sub_count`, `type`, `title`, `name`, `component`,
  `menu_sort`, `icon`, `path`, `i_frame`, `cache`, `hidden`,
  `permission`, `create_by`, `update_by`, `create_time`, `update_time`
)
SELECT
  `menu_id`, 0, 2, '异常日志清空', NULL, '',
  2, '', '', b'0', b'0', b'0',
  'errorLog:del', 'admin', 'admin', NOW(), NOW()
FROM `sys_menu`
WHERE `component` = 'monitor/log/errorLog'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'errorLog:del');

INSERT INTO `sys_menu` (
  `pid`, `sub_count`, `type`, `title`, `name`, `component`,
  `menu_sort`, `icon`, `path`, `i_frame`, `cache`, `hidden`,
  `permission`, `create_by`, `update_by`, `create_time`, `update_time`
)
SELECT
  `menu_id`, 0, 2, '在线用户强退', NULL, '',
  2, '', '', b'0', b'0', b'0',
  'online:del', 'admin', 'admin', NOW(), NOW()
FROM `sys_menu`
WHERE `component` = 'monitor/online/index'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'online:del');

INSERT INTO `sys_menu` (
  `pid`, `sub_count`, `type`, `title`, `name`, `component`,
  `menu_sort`, `icon`, `path`, `i_frame`, `cache`, `hidden`,
  `permission`, `create_by`, `update_by`, `create_time`, `update_time`
)
SELECT
  `menu_id`, 0, 2, '上传文件', NULL, '',
  2, '', '', b'0', b'0', b'0',
  'storage:add', 'admin', 'admin', NOW(), NOW()
FROM `sys_menu`
WHERE `component` = 'tools/storage/index'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'storage:add');

INSERT INTO `sys_menu` (
  `pid`, `sub_count`, `type`, `title`, `name`, `component`,
  `menu_sort`, `icon`, `path`, `i_frame`, `cache`, `hidden`,
  `permission`, `create_by`, `update_by`, `create_time`, `update_time`
)
SELECT
  `menu_id`, 0, 2, '文件编辑', NULL, '',
  3, '', '', b'0', b'0', b'0',
  'storage:edit', 'admin', 'admin', NOW(), NOW()
FROM `sys_menu`
WHERE `component` = 'tools/storage/index'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'storage:edit');

-- 3. 为超级管理员（role_id = 1）授予新增按钮权限
INSERT IGNORE INTO `sys_roles_menus` (`menu_id`, `role_id`)
SELECT `menu_id`, 1
FROM `sys_menu`
WHERE `permission` IN ('log:del', 'errorLog:del', 'online:del', 'storage:add', 'storage:edit')
  AND EXISTS (SELECT 1 FROM `sys_role` WHERE `role_id` = 1);

-- 4. 重新校正父菜单的 sub_count
UPDATE `sys_menu`
SET `sub_count` = (
  SELECT `cnt`
  FROM (
    SELECT COUNT(*) AS `cnt`
    FROM `sys_menu` c
    INNER JOIN `sys_menu` p ON c.`pid` = p.`menu_id`
    WHERE p.`component` = 'monitor/log/index'
  ) t
)
WHERE `component` = 'monitor/log/index';

UPDATE `sys_menu`
SET `sub_count` = (
  SELECT `cnt`
  FROM (
    SELECT COUNT(*) AS `cnt`
    FROM `sys_menu` c
    INNER JOIN `sys_menu` p ON c.`pid` = p.`menu_id`
    WHERE p.`component` = 'monitor/log/errorLog'
  ) t
)
WHERE `component` = 'monitor/log/errorLog';

UPDATE `sys_menu`
SET `sub_count` = (
  SELECT `cnt`
  FROM (
    SELECT COUNT(*) AS `cnt`
    FROM `sys_menu` c
    INNER JOIN `sys_menu` p ON c.`pid` = p.`menu_id`
    WHERE p.`component` = 'monitor/online/index'
  ) t
)
WHERE `component` = 'monitor/online/index';

UPDATE `sys_menu`
SET `sub_count` = (
  SELECT `cnt`
  FROM (
    SELECT COUNT(*) AS `cnt`
    FROM `sys_menu` c
    INNER JOIN `sys_menu` p ON c.`pid` = p.`menu_id`
    WHERE p.`component` = 'tools/storage/index'
  ) t
)
WHERE `component` = 'tools/storage/index';
