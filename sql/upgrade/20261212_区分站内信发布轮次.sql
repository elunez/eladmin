-- 在已创建 sys_notice 和 sys_notice_user 后执行。存量公告及阅读记录保留为第 0 轮。
-- 升级时停止旧版实例，待表结构变更完成后再启动新版。脚本可重复执行。

SET @eladmin_notice_version_sql := IF(
  EXISTS (SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_notice' AND COLUMN_NAME = 'publish_version'),
  'SELECT 1',
  'ALTER TABLE `sys_notice` ADD COLUMN `publish_version` int NOT NULL DEFAULT 0 COMMENT ''发布轮次''');
PREPARE eladmin_notice_version FROM @eladmin_notice_version_sql;
EXECUTE eladmin_notice_version;
DEALLOCATE PREPARE eladmin_notice_version;

SET @eladmin_notice_user_version_sql := IF(
  EXISTS (SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_notice_user' AND COLUMN_NAME = 'publish_version'),
  'SELECT 1',
  'ALTER TABLE `sys_notice_user` ADD COLUMN `publish_version` int NOT NULL DEFAULT 0 COMMENT ''发布轮次''');
PREPARE eladmin_notice_user_version FROM @eladmin_notice_user_version_sql;
EXECUTE eladmin_notice_user_version;
DEALLOCATE PREPARE eladmin_notice_user_version;

SET @eladmin_notice_drop_index_sql := IF(
  EXISTS (SELECT 1 FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_notice_user' AND INDEX_NAME = 'uniq_notice_user'),
  'ALTER TABLE `sys_notice_user` DROP INDEX `uniq_notice_user`',
  'SELECT 1');
PREPARE eladmin_notice_drop_index FROM @eladmin_notice_drop_index_sql;
EXECUTE eladmin_notice_drop_index;
DEALLOCATE PREPARE eladmin_notice_drop_index;

SET @eladmin_notice_add_index_sql := IF(
  EXISTS (SELECT 1 FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_notice_user' AND INDEX_NAME = 'uniq_notice_version_user'),
  'SELECT 1',
  'ALTER TABLE `sys_notice_user` ADD UNIQUE KEY `uniq_notice_version_user` (`notice_id`, `publish_version`, `user_id`)');
PREPARE eladmin_notice_add_index FROM @eladmin_notice_add_index_sql;
EXECUTE eladmin_notice_add_index;
DEALLOCATE PREPARE eladmin_notice_add_index;
