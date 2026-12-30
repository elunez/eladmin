-- 收紧默认普通用户角色（code = 'user'）的全局监控、审计日志及高危系统工具权限（幂等可重复执行）
-- 说明：普通用户查看个人操作记录请走 /api/logs/user；执行后请清理 Redis 中 user_login_cache:*、role::auth:*、menu::user:* 缓存（或在角色管理中重新保存「普通用户」角色）

DELETE rm
FROM `sys_roles_menus` rm
INNER JOIN `sys_role` r ON rm.`role_id` = r.`role_id`
INNER JOIN `sys_menu` m ON rm.`menu_id` = m.`menu_id`
WHERE r.`code` = 'user'
  AND (
    m.`permission` IN (
      'log:list', 'log:del',
      'errorLog:list', 'errorLog:del',
      'monitor:list', 'cache:list',
      'email:manage', 'alipay:manage', 'generator:manage'
    )
    OR m.`component` IN (
      'monitor/log/index',
      'monitor/log/errorLog',
      'monitor/sql/index',
      'monitor/server/index',
      'monitor/cache/index',
      'tools/email/index',
      'tools/aliPay/index',
      'generator/index',
      'generator/config',
      'generator/preview'
    )
  );

-- 若收回上述菜单后「系统监控」「系统工具」目录下已无该角色可访问子菜单，一并移除空目录授权
DELETE rm
FROM `sys_roles_menus` rm
INNER JOIN `sys_role` r ON rm.`role_id` = r.`role_id`
INNER JOIN `sys_menu` p ON rm.`menu_id` = p.`menu_id`
LEFT JOIN (
  SELECT DISTINCT c.`pid`, crm.`role_id`
  FROM `sys_menu` c
  INNER JOIN `sys_roles_menus` crm ON crm.`menu_id` = c.`menu_id`
  WHERE c.`pid` IS NOT NULL
) child ON child.`pid` = p.`menu_id` AND child.`role_id` = r.`role_id`
WHERE r.`code` = 'user'
  AND p.`type` = 0
  AND p.`path` IN ('monitor', 'sys-tools')
  AND child.`pid` IS NULL;
