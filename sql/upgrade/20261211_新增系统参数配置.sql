-- =====================================================================
-- 新增「系统参数配置」表、内置参数与菜单权限增量脚本（适用于 eladmin-jpa 与 eladmin-mp）
-- 变更说明（支持幂等重复执行）：
--   1. 幂等创建 `sys_config` 表并初始化 10 条系统内置参数：
--      - sys.user.initPassword（用户初始密码，默认 123456）
--      - sys.account.captchaEnabled（登录验证码开关，默认 true）
--      - sys.account.singleLogin（账号单点登录开关，默认 false）
--      - sys.site.title（系统名称，默认 ELADMIN 管理系统）
--      - sys.site.footerTxt（页脚版权文案）
--      - sys.site.caseNumber（站点备案号，默认空）
--      - sys.account.captchaType（登录验证码类型，默认 arithmetic）
--      - sys.account.captchaExpiration（验证码有效期，默认 2 分钟）
--      - sys.file.maxSize（文件上传大小上限，默认 100 MB）
--      - sys.file.avatarMaxSize（头像上传大小上限，默认 5 MB）
--   2. 在「系统管理」（menu_id = 1）下幂等新增「参数配置」菜单（config:list）及新增/编辑/删除按钮权限；
--   3. 为超级管理员角色（role_id = 1）授予上述菜单与按钮权限，并重新校正相关菜单 sub_count；
--   4. 执行完成后请清理 Redis 中的菜单、角色及参数缓存（menu::*、role::*、config::*）并重新登录。
-- =====================================================================

-- 1. 幂等创建并升级 sys_config 表（支持空字符串参数值）
CREATE TABLE IF NOT EXISTS `sys_config` (
  `config_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '参数ID',
  `name` varchar(120) NOT NULL COMMENT '参数名称',
  `config_key` varchar(120) NOT NULL COMMENT '参数键名',
  `config_value` varchar(1000) NOT NULL DEFAULT '' COMMENT '参数键值',
  `built_in` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否系统内置（1是 0否）',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(255) DEFAULT NULL COMMENT '创建者',
  `update_by` varchar(255) DEFAULT NULL COMMENT '更新者',
  `create_time` datetime DEFAULT NULL COMMENT '创建日期',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`config_id`) USING BTREE,
  UNIQUE KEY `uniq_config_key` (`config_key`),
  KEY `idx_built_in` (`built_in`)
) ENGINE=InnoDB AUTO_INCREMENT=11 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=COMPACT COMMENT='系统参数配置';

ALTER TABLE `sys_config` MODIFY COLUMN `config_value` varchar(1000) NOT NULL DEFAULT '' COMMENT '参数键值';

-- 2. 幂等初始化系统内置参数
INSERT IGNORE INTO `sys_config` (
  `name`, `config_key`, `config_value`, `built_in`, `remark`, `create_by`, `update_by`, `create_time`, `update_time`
) VALUES
  ('用户初始密码', 'sys.user.initPassword', '123456', b'1', '新建用户或批量导入用户时的默认初始密码', 'admin', 'admin', NOW(), NOW()),
  ('登录验证码开关', 'sys.account.captchaEnabled', 'true', b'1', '是否开启登录图形验证码校验（true 开启，false 关闭；生产环境建议保持开启）', 'admin', 'admin', NOW(), NOW()),
  ('账号单点登录', 'sys.account.singleLogin', 'false', b'1', '是否开启单用户登录限制（true 开启后新登录会踢掉旧会话，false 允许同账号多端在线）', 'admin', 'admin', NOW(), NOW()),
  ('系统名称', 'sys.site.title', 'ELADMIN 管理系统', b'1', '系统名称，展示在浏览器标题、侧边栏和登录页', 'admin', 'admin', NOW(), NOW()),
  ('页脚版权文案', 'sys.site.footerTxt', '© 2018-2026 Zheng Jie <a href="http://www.apache.org/licenses/LICENSE-2.0" target="_blank">Apache License 2.0</a>', b'1', '页面底部版权文案（支持 HTML 链接，留空可隐藏）', 'admin', 'admin', NOW(), NOW()),
  ('站点备案号', 'sys.site.caseNumber', '', b'1', '站点底部展示的 ICP 备案号（留空则不显示）', 'admin', 'admin', NOW(), NOW()),
  ('登录验证码类型', 'sys.account.captchaType', 'arithmetic', b'1', '登录图形验证码样式：arithmetic（算术）、spec（字符）、gif（动图）、chinese（中文）、chinese_gif（中文动图），配置无效或留空默认使用 arithmetic', 'admin', 'admin', NOW(), NOW()),
  ('验证码有效期', 'sys.account.captchaExpiration', '2', b'1', '登录图形验证码有效期（单位：分钟，需为正整数）', 'admin', 'admin', NOW(), NOW()),
  ('文件上传大小上限', 'sys.file.maxSize', '100', b'1', '本地文件上传允许的最大体积（单位：MB，需为正整数）', 'admin', 'admin', NOW(), NOW()),
  ('头像上传大小上限', 'sys.file.avatarMaxSize', '5', b'1', '用户头像上传允许的最大体积（单位：MB，需为正整数）', 'admin', 'admin', NOW(), NOW());

-- 3. 幂等新增「参数配置」菜单与按钮权限
INSERT INTO `sys_menu` (
  `pid`, `sub_count`, `type`, `title`, `name`, `component`,
  `menu_sort`, `icon`, `path`, `i_frame`, `cache`, `hidden`,
  `permission`, `create_by`, `update_by`, `create_time`, `update_time`
)
SELECT
  1, 3, 1, '参数配置', 'SysConfig', 'system/config/index',
  9, 'parameters', 'config', b'0', b'0', b'0',
  'config:list', 'admin', 'admin', NOW(), NOW()
FROM DUAL
WHERE EXISTS (SELECT 1 FROM `sys_menu` WHERE `menu_id` = 1)
  AND NOT EXISTS (
    SELECT 1 FROM `sys_menu`
    WHERE `component` = 'system/config/index'
       OR `name` = 'SysConfig'
       OR `title` = '参数配置'
  );

UPDATE `sys_menu`
SET `icon` = 'parameters'
WHERE `component` = 'system/config/index'
  AND `icon` = 'system1';

INSERT INTO `sys_menu` (
  `pid`, `sub_count`, `type`, `title`, `name`, `component`,
  `menu_sort`, `icon`, `path`, `i_frame`, `cache`, `hidden`,
  `permission`, `create_by`, `update_by`, `create_time`, `update_time`
)
SELECT
  `menu_id`, 0, 2, '参数新增', NULL, '',
  2, '', '', b'0', b'0', b'0',
  'config:add', 'admin', 'admin', NOW(), NOW()
FROM `sys_menu`
WHERE `component` = 'system/config/index'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'config:add');

INSERT INTO `sys_menu` (
  `pid`, `sub_count`, `type`, `title`, `name`, `component`,
  `menu_sort`, `icon`, `path`, `i_frame`, `cache`, `hidden`,
  `permission`, `create_by`, `update_by`, `create_time`, `update_time`
)
SELECT
  `menu_id`, 0, 2, '参数编辑', NULL, '',
  3, '', '', b'0', b'0', b'0',
  'config:edit', 'admin', 'admin', NOW(), NOW()
FROM `sys_menu`
WHERE `component` = 'system/config/index'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'config:edit');

INSERT INTO `sys_menu` (
  `pid`, `sub_count`, `type`, `title`, `name`, `component`,
  `menu_sort`, `icon`, `path`, `i_frame`, `cache`, `hidden`,
  `permission`, `create_by`, `update_by`, `create_time`, `update_time`
)
SELECT
  `menu_id`, 0, 2, '参数删除', NULL, '',
  4, '', '', b'0', b'0', b'0',
  'config:del', 'admin', 'admin', NOW(), NOW()
FROM `sys_menu`
WHERE `component` = 'system/config/index'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'config:del');

-- 4. 为超级管理员（role_id = 1）授予权限
INSERT IGNORE INTO `sys_roles_menus` (`menu_id`, `role_id`)
SELECT `menu_id`, 1
FROM `sys_menu`
WHERE (`component` = 'system/config/index' OR `permission` IN ('config:add', 'config:edit', 'config:del'))
  AND EXISTS (SELECT 1 FROM `sys_role` WHERE `role_id` = 1);

-- 5. 重新校正「系统管理」与「参数配置」菜单的 sub_count
UPDATE `sys_menu`
SET `sub_count` = (
  SELECT `cnt`
  FROM (
    SELECT COUNT(*) AS `cnt` FROM `sys_menu` WHERE `pid` = 1
  ) t
)
WHERE `menu_id` = 1;

UPDATE `sys_menu`
SET `sub_count` = (
  SELECT `cnt`
  FROM (
    SELECT COUNT(*) AS `cnt`
    FROM `sys_menu` c
    INNER JOIN `sys_menu` p ON c.`pid` = p.`menu_id`
    WHERE p.`component` = 'system/config/index'
  ) t
)
WHERE `component` = 'system/config/index';
