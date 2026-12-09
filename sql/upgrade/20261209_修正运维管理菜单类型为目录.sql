-- =====================================================================
-- 修正「运维管理」节点类型为目录（eladmin-mp / eladmin-jpa 通用）
-- 变更说明：
--   1. 将顶级节点「运维管理」（menu_id = 90，path = 'mnt'）的 type 由 1（菜单）修正为 0（目录）；
--   2. 按目录字段规范同步清空组件名称 name、组件路径 component、权限标识 permission，并将 cache 设为 b'0'；
--   3. 仅在 component 为空（NULL 或 ''）且当前为菜单（type = 1）时生效，可重复执行；
--   4. 执行完成后请清理 Redis 缓存（menu::*）并刷新页面。
-- =====================================================================

UPDATE `sys_menu`
SET `type` = 0,
    `name` = NULL,
    `component` = NULL,
    `permission` = NULL,
    `cache` = b'0'
WHERE `menu_id` = 90
  AND `pid` IS NULL
  AND `path` = 'mnt'
  AND `type` = 1
  AND (`component` IS NULL OR `component` = '');
