-- =====================================================================
-- 登录安全锁定、系统参数排序优化与独立登录日志增量脚本（适用于 eladmin-jpa 与 eladmin-mp）
-- 变更说明（支持幂等重复执行）：
--   1. 为 `sys_config` 新增 `config_sort` 排序字段与索引，并校准 12 条系统内置参数排序
--      （「页脚版权文案」90、「站点备案号」91 置于内置参数末尾）；
--   2. 幂等初始化登录失败锁定系统参数：
--      - sys.account.loginMaxFailCount（登录失败锁定次数，默认 5 次，填 0 关闭）
--      - sys.account.loginLockMinutes（登录锁定时长，默认 10 分钟）
--   3. 幂等创建独立登录日志表 `sys_login_log`；
--   4. 在「系统监控」（menu_id = 6）下幂等新增「登录日志」菜单（loginLog:list）及删除、解锁按钮权限，
--      授予超级管理员角色（role_id = 1）并重新校正相关菜单 sub_count；
--   5. 执行完成后请清理 Redis 中的菜单、角色及参数缓存（menu::*、role::*、config::*）并重新登录。
-- =====================================================================

-- 1. 幂等为 sys_config 增加 config_sort 列与 idx_config_sort 索引
SET @eladmin_col_exists := (
  SELECT COUNT(*)
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'sys_config'
    AND COLUMN_NAME = 'config_sort'
);
SET @eladmin_add_col_sql := IF(
  @eladmin_col_exists = 0,
  'ALTER TABLE `sys_config` ADD COLUMN `config_sort` int(5) NOT NULL DEFAULT 99 COMMENT ''排序'' AFTER `built_in`',
  'SELECT 1'
);
PREPARE stmt_add_col FROM @eladmin_add_col_sql;
EXECUTE stmt_add_col;
DEALLOCATE PREPARE stmt_add_col;

SET @eladmin_idx_exists := (
  SELECT COUNT(*)
  FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'sys_config'
    AND INDEX_NAME = 'idx_config_sort'
);
SET @eladmin_add_idx_sql := IF(
  @eladmin_idx_exists = 0,
  'ALTER TABLE `sys_config` ADD KEY `idx_config_sort` (`config_sort`)',
  'SELECT 1'
);
PREPARE stmt_add_idx FROM @eladmin_add_idx_sql;
EXECUTE stmt_add_idx;
DEALLOCATE PREPARE stmt_add_idx;

-- 2. 幂等初始化登录失败锁定相关内置参数，并调整版权文案与备案号排序到最后
INSERT IGNORE INTO `sys_config` (
  `name`, `config_key`, `config_value`, `built_in`, `config_sort`, `remark`, `create_by`, `update_by`, `create_time`, `update_time`
) VALUES
  ('登录失败锁定次数', 'sys.account.loginMaxFailCount', '5', b'1', 7, '连续登录失败达到该次数后临时锁定账号（填 0 表示关闭锁定，默认 5 次）', 'admin', 'admin', NOW(), NOW()),
  ('登录锁定时长', 'sys.account.loginLockMinutes', '10', b'1', 8, '账号触发登录失败锁定后的自动解锁时长（单位：分钟，需为正整数，默认 10 分钟）', 'admin', 'admin', NOW(), NOW());

UPDATE `sys_config`
SET `config_sort` = CASE `config_key`
  WHEN 'sys.site.title' THEN 1
  WHEN 'sys.user.initPassword' THEN 2
  WHEN 'sys.account.captchaEnabled' THEN 3
  WHEN 'sys.account.captchaType' THEN 4
  WHEN 'sys.account.captchaExpiration' THEN 5
  WHEN 'sys.account.singleLogin' THEN 6
  WHEN 'sys.account.loginMaxFailCount' THEN 7
  WHEN 'sys.account.loginLockMinutes' THEN 8
  WHEN 'sys.file.maxSize' THEN 9
  WHEN 'sys.file.avatarMaxSize' THEN 10
  WHEN 'sys.site.footerTxt' THEN 90
  WHEN 'sys.site.caseNumber' THEN 91
  ELSE `config_sort`
END
WHERE `config_key` IN (
  'sys.site.title',
  'sys.user.initPassword',
  'sys.account.captchaEnabled',
  'sys.account.captchaType',
  'sys.account.captchaExpiration',
  'sys.account.singleLogin',
  'sys.account.loginMaxFailCount',
  'sys.account.loginLockMinutes',
  'sys.file.maxSize',
  'sys.file.avatarMaxSize',
  'sys.site.footerTxt',
  'sys.site.caseNumber'
);

-- 3. 幂等创建独立登录日志表 sys_login_log
CREATE TABLE IF NOT EXISTS `sys_login_log` (
  `login_log_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT 'ID',
  `username` varchar(100) DEFAULT NULL COMMENT '用户名',
  `status` bit(1) NOT NULL DEFAULT b'1' COMMENT '登录状态（1成功 0失败）',
  `msg` varchar(255) DEFAULT NULL COMMENT '提示消息',
  `request_ip` varchar(64) DEFAULT NULL COMMENT '登录IP',
  `address` varchar(255) DEFAULT NULL COMMENT '登录地点',
  `browser` varchar(100) DEFAULT NULL COMMENT '浏览器',
  `os` varchar(100) DEFAULT NULL COMMENT '操作系统',
  `create_time` datetime DEFAULT NULL COMMENT '登录时间',
  PRIMARY KEY (`login_log_id`) USING BTREE,
  KEY `idx_username` (`username`),
  KEY `idx_status` (`status`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=COMPACT COMMENT='系统登录日志';

-- 4. 幂等新增「登录日志」菜单与按钮权限
INSERT INTO `sys_menu` (
  `pid`, `sub_count`, `type`, `title`, `name`, `component`,
  `menu_sort`, `icon`, `path`, `i_frame`, `cache`, `hidden`,
  `permission`, `create_by`, `update_by`, `create_time`, `update_time`
)
SELECT
  6, 2, 1, '登录日志', 'LoginLog', 'monitor/loginLog/index',
  13, 'login', 'loginLog', b'0', b'0', b'0',
  'loginLog:list', 'admin', 'admin', NOW(), NOW()
FROM DUAL
WHERE EXISTS (SELECT 1 FROM `sys_menu` WHERE `menu_id` = 6)
  AND NOT EXISTS (
    SELECT 1 FROM `sys_menu`
    WHERE `component` = 'monitor/loginLog/index'
       OR `name` = 'LoginLog'
       OR `title` = '登录日志'
  );

INSERT INTO `sys_menu` (
  `pid`, `sub_count`, `type`, `title`, `name`, `component`,
  `menu_sort`, `icon`, `path`, `i_frame`, `cache`, `hidden`,
  `permission`, `create_by`, `update_by`, `create_time`, `update_time`
)
SELECT
  `menu_id`, 0, 2, '登录日志删除', NULL, '',
  2, '', '', b'0', b'0', b'0',
  'loginLog:del', 'admin', 'admin', NOW(), NOW()
FROM `sys_menu`
WHERE `component` = 'monitor/loginLog/index'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'loginLog:del');

INSERT INTO `sys_menu` (
  `pid`, `sub_count`, `type`, `title`, `name`, `component`,
  `menu_sort`, `icon`, `path`, `i_frame`, `cache`, `hidden`,
  `permission`, `create_by`, `update_by`, `create_time`, `update_time`
)
SELECT
  `menu_id`, 0, 2, '账号解锁', NULL, '',
  3, '', '', b'0', b'0', b'0',
  'loginLog:unlock', 'admin', 'admin', NOW(), NOW()
FROM `sys_menu`
WHERE `component` = 'monitor/loginLog/index'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'loginLog:unlock');

-- 5. 为超级管理员（role_id = 1）授予权限
INSERT IGNORE INTO `sys_roles_menus` (`menu_id`, `role_id`)
SELECT `menu_id`, 1
FROM `sys_menu`
WHERE (`component` = 'monitor/loginLog/index' OR `permission` IN ('loginLog:del', 'loginLog:unlock'))
  AND EXISTS (SELECT 1 FROM `sys_role` WHERE `role_id` = 1);

-- 6. 重新校正「系统监控」与「登录日志」菜单的 sub_count
UPDATE `sys_menu`
SET `sub_count` = (
  SELECT `cnt`
  FROM (
    SELECT COUNT(*) AS `cnt` FROM `sys_menu` WHERE `pid` = 6
  ) t
)
WHERE `menu_id` = 6;

UPDATE `sys_menu`
SET `sub_count` = (
  SELECT `cnt`
  FROM (
    SELECT COUNT(*) AS `cnt`
    FROM `sys_menu` c
    INNER JOIN `sys_menu` p ON c.`pid` = p.`menu_id`
    WHERE p.`component` = 'monitor/loginLog/index'
  ) t
)
WHERE `component` = 'monitor/loginLog/index';
