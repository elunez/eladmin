-- =====================================================================
-- 移除「运维管理」模块菜单权限与数据表（eladmin-mp / eladmin-jpa 通用）
-- 适用范围：从旧版本升级至 JPA v3.0 / MP v2.0（已移除 eladmin-maint 模块）的存量库
-- 注意事项：
--   1. 如需保留历史服务器、应用、部署或数据库配置记录，执行前请先备份 mnt_* 6 张表，
--      或按需注释脚本末尾的 DROP TABLE 语句。
--   2. 脚本幂等，可重复执行，兼容 MySQL 5.7 / 8.0。
-- =====================================================================

DROP TEMPORARY TABLE IF EXISTS tmp_removed_maint_menus;
CREATE TEMPORARY TABLE tmp_removed_maint_menus (
  menu_id BIGINT NOT NULL PRIMARY KEY
);

-- 1. 定位「运维管理」顶级目录及已知运维权限标识节点
INSERT IGNORE INTO tmp_removed_maint_menus (menu_id)
SELECT menu_id FROM sys_menu
WHERE (menu_id = 90 AND (title = '运维管理' OR path = 'mnt'))
   OR path IN ('mnt', 'maint/serverDeploy', 'maint/app', 'maint/deploy', 'maint/deployHistory', 'maint/database')
   OR component LIKE 'maint/%'
   OR component LIKE 'mnt/%'
   OR permission IN (
     'serverDeploy:list', 'serverDeploy:add', 'serverDeploy:edit', 'serverDeploy:del',
     'app:list', 'app:add', 'app:edit', 'app:del',
     'deploy:list', 'deploy:add', 'deploy:edit', 'deploy:del',
     'deployHistory:list', 'deployHistory:del',
     'database:list', 'database:add', 'database:edit', 'database:del', 'database:execute'
   );

-- 2. 展开两级子菜单与按钮节点（避免遗漏自定义挂在运维目录下的子项）
DROP TEMPORARY TABLE IF EXISTS tmp_removed_maint_menus_lvl1;
CREATE TEMPORARY TABLE tmp_removed_maint_menus_lvl1 AS SELECT menu_id FROM tmp_removed_maint_menus;
INSERT IGNORE INTO tmp_removed_maint_menus (menu_id)
SELECT m.menu_id FROM sys_menu m
INNER JOIN tmp_removed_maint_menus_lvl1 p ON m.pid = p.menu_id;

DROP TEMPORARY TABLE IF EXISTS tmp_removed_maint_menus_lvl2;
CREATE TEMPORARY TABLE tmp_removed_maint_menus_lvl2 AS SELECT menu_id FROM tmp_removed_maint_menus;
INSERT IGNORE INTO tmp_removed_maint_menus (menu_id)
SELECT m.menu_id FROM sys_menu m
INNER JOIN tmp_removed_maint_menus_lvl2 p ON m.pid = p.menu_id;

-- 3. 清理角色-菜单关联与菜单记录
DELETE FROM sys_roles_menus
WHERE menu_id IN (SELECT menu_id FROM tmp_removed_maint_menus);

DELETE FROM sys_menu
WHERE menu_id IN (SELECT menu_id FROM tmp_removed_maint_menus);

DROP TEMPORARY TABLE IF EXISTS tmp_removed_maint_menus_lvl2;
DROP TEMPORARY TABLE IF EXISTS tmp_removed_maint_menus_lvl1;
DROP TEMPORARY TABLE IF EXISTS tmp_removed_maint_menus;

-- 4. 移除运维管理 6 张业务表（先删关联从表，再删主表；如需保留历史数据请先备份）
DROP TABLE IF EXISTS `mnt_deploy_server`;
DROP TABLE IF EXISTS `mnt_deploy_history`;
DROP TABLE IF EXISTS `mnt_deploy`;
DROP TABLE IF EXISTS `mnt_app`;
DROP TABLE IF EXISTS `mnt_database`;
DROP TABLE IF EXISTS `mnt_server`;
