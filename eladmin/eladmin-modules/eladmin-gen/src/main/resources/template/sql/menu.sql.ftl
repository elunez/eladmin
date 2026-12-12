-- ${apiAliasSql} 菜单与按钮权限初始化脚本
-- 说明：请先将 @parent_id 改为实际父目录菜单 ID（0 表示顶级菜单）；
-- 执行后请在「角色管理」重新分配权限，或清理 Redis 中的 menu::user:* 与 role::auth:* 缓存。
SET @parent_id = 0;

INSERT INTO `sys_menu` (`pid`, `sub_count`, `type`, `title`, `name`, `component`, `menu_sort`, `icon`, `path`, `i_frame`, `cache`, `hidden`, `permission`, `create_by`, `update_by`, `create_time`, `update_time`)
VALUES (@parent_id, 3, 1, '${apiAliasSql}', '${className}', '${viewPathSql}/index', 99, 'menu', '${changeClassName}', b'0', b'0', b'0', '${changeClassName}:list', 'admin', 'admin', NOW(), NOW());

SET @menu_id = LAST_INSERT_ID();

INSERT INTO `sys_menu` (`pid`, `sub_count`, `type`, `title`, `name`, `component`, `menu_sort`, `icon`, `path`, `i_frame`, `cache`, `hidden`, `permission`, `create_by`, `update_by`, `create_time`, `update_time`)
VALUES
(@menu_id, 0, 2, '新增${apiAliasSql}', NULL, NULL, 1, NULL, NULL, b'0', b'0', b'0', '${changeClassName}:add', 'admin', 'admin', NOW(), NOW()),
(@menu_id, 0, 2, '编辑${apiAliasSql}', NULL, NULL, 2, NULL, NULL, b'0', b'0', b'0', '${changeClassName}:edit', 'admin', 'admin', NOW(), NOW()),
(@menu_id, 0, 2, '删除${apiAliasSql}', NULL, NULL, 3, NULL, NULL, b'0', b'0', b'0', '${changeClassName}:del', 'admin', 'admin', NOW(), NOW());
