-- =====================================================================
-- 新增「通知公告 / 站内信」表、初始体验公告与菜单权限增量脚本（适用于 eladmin-jpa 与 eladmin-mp）
-- 变更说明（支持幂等重复执行）：
--   1. 幂等创建 `sys_notice` 与 `sys_notice_user` 表；
--   2. 仅当 `sys_notice` 为空时插入一条初始欢迎公告；
--   3. 在「系统管理」（menu_id = 1）下幂等新增「通知公告」菜单（notice:list）
--      及新增/编辑/删除/发布按钮权限，授予超级管理员角色（role_id = 1）并校正 sub_count；
--   4. 执行完成后请清理 Redis 中的菜单、角色缓存（menu::*、role::*）并重新登录。
-- =====================================================================

-- 1. 幂等创建 sys_notice 与 sys_notice_user 表
CREATE TABLE IF NOT EXISTS `sys_notice` (
  `notice_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '通知ID',
  `title` varchar(150) NOT NULL COMMENT '标题',
  `type` varchar(20) NOT NULL DEFAULT 'NOTICE' COMMENT '类型：NOTICE通知 / ANNOUNCEMENT公告',
  `level` varchar(20) NOT NULL DEFAULT 'NORMAL' COMMENT '级别：NORMAL普通 / IMPORTANT重要 / URGENT紧急',
  `content` text NOT NULL COMMENT '内容',
  `target_type` varchar(20) NOT NULL DEFAULT 'ALL' COMMENT '推送范围：ALL全部用户 / USER指定用户',
  `target_user_ids` varchar(2000) DEFAULT NULL COMMENT '指定接收用户ID列表（逗号分隔）',
  `status` varchar(20) NOT NULL DEFAULT 'DRAFT' COMMENT '状态：DRAFT草稿 / PUBLISHED已发布 / REVOKED已撤回',
  `publish_time` datetime DEFAULT NULL COMMENT '发布时间',
  `revoke_time` datetime DEFAULT NULL COMMENT '撤回时间',
  `create_by` varchar(255) DEFAULT NULL COMMENT '创建者',
  `update_by` varchar(255) DEFAULT NULL COMMENT '更新者',
  `create_time` datetime DEFAULT NULL COMMENT '创建日期',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`notice_id`) USING BTREE,
  KEY `idx_status_publish_time` (`status`, `publish_time`),
  KEY `idx_type` (`type`),
  KEY `idx_target_type` (`target_type`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=COMPACT COMMENT='系统通知公告';

CREATE TABLE IF NOT EXISTS `sys_notice_user` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT 'ID',
  `notice_id` bigint(20) NOT NULL COMMENT '通知ID',
  `user_id` bigint(20) NOT NULL COMMENT '用户ID',
  `is_read` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否已读（1已读 0未读）',
  `read_time` datetime DEFAULT NULL COMMENT '阅读时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `uniq_notice_user` (`notice_id`, `user_id`),
  KEY `idx_user_read` (`user_id`, `is_read`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=COMPACT COMMENT='用户通知阅读记录';

-- 2. 仅当表为空时插入一条欢迎公告
INSERT INTO `sys_notice` (
  `title`, `type`, `level`, `content`, `target_type`, `target_user_ids`,
  `status`, `publish_time`, `revoke_time`, `create_by`, `update_by`, `create_time`, `update_time`
)
SELECT
  '欢迎使用 ELADMIN 管理系统', 'ANNOUNCEMENT', 'NORMAL',
  '通知公告与站内信模块已启用，支持全员公告与指定用户站内信，并基于 WebSocket 实时推送到右上角消息中心。',
  'ALL', NULL, 'PUBLISHED', NOW(), NULL, 'admin', 'admin', NOW(), NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_notice`);

-- 3. 幂等新增「通知公告」菜单与按钮权限
INSERT INTO `sys_menu` (
  `pid`, `sub_count`, `type`, `title`, `name`, `component`,
  `menu_sort`, `icon`, `path`, `i_frame`, `cache`, `hidden`,
  `permission`, `create_by`, `update_by`, `create_time`, `update_time`
)
SELECT
  1, 4, 1, '通知公告', 'Notice', 'system/notice/index',
  10, 'gonggao', 'notice', b'0', b'0', b'0',
  'notice:list', 'admin', 'admin', NOW(), NOW()
FROM DUAL
WHERE EXISTS (SELECT 1 FROM `sys_menu` WHERE `menu_id` = 1)
  AND NOT EXISTS (
    SELECT 1 FROM `sys_menu`
    WHERE `component` = 'system/notice/index'
       OR `name` = 'Notice'
       OR `title` = '通知公告'
  );

INSERT INTO `sys_menu` (
  `pid`, `sub_count`, `type`, `title`, `name`, `component`,
  `menu_sort`, `icon`, `path`, `i_frame`, `cache`, `hidden`,
  `permission`, `create_by`, `update_by`, `create_time`, `update_time`
)
SELECT
  `menu_id`, 0, 2, '通知新增', NULL, '',
  2, '', '', b'0', b'0', b'0',
  'notice:add', 'admin', 'admin', NOW(), NOW()
FROM `sys_menu`
WHERE `component` = 'system/notice/index'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'notice:add');

INSERT INTO `sys_menu` (
  `pid`, `sub_count`, `type`, `title`, `name`, `component`,
  `menu_sort`, `icon`, `path`, `i_frame`, `cache`, `hidden`,
  `permission`, `create_by`, `update_by`, `create_time`, `update_time`
)
SELECT
  `menu_id`, 0, 2, '通知编辑', NULL, '',
  3, '', '', b'0', b'0', b'0',
  'notice:edit', 'admin', 'admin', NOW(), NOW()
FROM `sys_menu`
WHERE `component` = 'system/notice/index'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'notice:edit');

INSERT INTO `sys_menu` (
  `pid`, `sub_count`, `type`, `title`, `name`, `component`,
  `menu_sort`, `icon`, `path`, `i_frame`, `cache`, `hidden`,
  `permission`, `create_by`, `update_by`, `create_time`, `update_time`
)
SELECT
  `menu_id`, 0, 2, '通知删除', NULL, '',
  4, '', '', b'0', b'0', b'0',
  'notice:del', 'admin', 'admin', NOW(), NOW()
FROM `sys_menu`
WHERE `component` = 'system/notice/index'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'notice:del');

INSERT INTO `sys_menu` (
  `pid`, `sub_count`, `type`, `title`, `name`, `component`,
  `menu_sort`, `icon`, `path`, `i_frame`, `cache`, `hidden`,
  `permission`, `create_by`, `update_by`, `create_time`, `update_time`
)
SELECT
  `menu_id`, 0, 2, '通知发布', NULL, '',
  5, '', '', b'0', b'0', b'0',
  'notice:publish', 'admin', 'admin', NOW(), NOW()
FROM `sys_menu`
WHERE `component` = 'system/notice/index'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'notice:publish');

-- 4. 为超级管理员（role_id = 1）授予权限
INSERT IGNORE INTO `sys_roles_menus` (`menu_id`, `role_id`)
SELECT `menu_id`, 1
FROM `sys_menu`
WHERE (`component` = 'system/notice/index' OR `permission` IN ('notice:add', 'notice:edit', 'notice:del', 'notice:publish'))
  AND EXISTS (SELECT 1 FROM `sys_role` WHERE `role_id` = 1);

-- 5. 重新校正「系统管理」与「通知公告」菜单的 sub_count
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
    WHERE p.`component` = 'system/notice/index'
  ) t
)
WHERE `component` = 'system/notice/index';
