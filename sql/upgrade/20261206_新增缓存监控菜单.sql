-- =====================================================================
-- 新增「缓存监控」独立菜单增量脚本（适用于 eladmin-jpa 与 eladmin-mp）
-- 变更说明：
--   1. 在「系统监控」（menu_id = 6）下幂等新增「缓存监控」菜单（权限：cache:list）；
--   2. 为管理员（role_id = 1）与普通用户（role_id = 2）授予该菜单权限；
--   3. 重新校正「系统监控」目录的 sub_count；
--   4. 执行完成后请清理 Redis 中的菜单与角色缓存（menu::*、role::*）并重新登录。
-- =====================================================================

-- 1. 幂等新增「缓存监控」菜单
INSERT INTO `sys_menu` (
  `pid`, `sub_count`, `type`, `title`, `name`, `component`,
  `menu_sort`, `icon`, `path`, `i_frame`, `cache`, `hidden`,
  `permission`, `create_by`, `update_by`, `create_time`, `update_time`
)
SELECT
  6, 0, 1, '缓存监控', 'CacheMonitor', 'monitor/cache/index',
  15, 'redis', 'cache', b'0', b'0', b'0',
  'cache:list', 'admin', 'admin', NOW(), NOW()
FROM DUAL
WHERE EXISTS (SELECT 1 FROM `sys_menu` WHERE `menu_id` = 6)
  AND NOT EXISTS (
    SELECT 1 FROM `sys_menu`
    WHERE `component` = 'monitor/cache/index'
       OR `name` = 'CacheMonitor'
       OR `title` = '缓存监控'
  );

-- 2. 为管理员与普通用户补充菜单授权（与「服务监控」「SQL监控」保持一致）
INSERT IGNORE INTO `sys_roles_menus` (`menu_id`, `role_id`)
SELECT `menu_id`, 1
FROM `sys_menu`
WHERE `component` = 'monitor/cache/index'
  AND EXISTS (SELECT 1 FROM `sys_role` WHERE `role_id` = 1);

INSERT IGNORE INTO `sys_roles_menus` (`menu_id`, `role_id`)
SELECT `menu_id`, 2
FROM `sys_menu`
WHERE `component` = 'monitor/cache/index'
  AND EXISTS (SELECT 1 FROM `sys_role` WHERE `role_id` = 2);

-- 3. 校正「系统监控」目录的 sub_count
UPDATE `sys_menu`
SET `sub_count` = (
  SELECT `cnt`
  FROM (
    SELECT COUNT(*) AS `cnt` FROM `sys_menu` WHERE `pid` = 6
  ) t
)
WHERE `menu_id` = 6;
