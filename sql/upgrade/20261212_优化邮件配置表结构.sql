-- 邮件配置表结构优化增量升级脚本（幂等）
-- 说明：修正历史字段注释，新增可选独立 SMTP 登录账号（auth_user）与加密方式（security_type）

ALTER TABLE `tool_email_config`
  MODIFY COLUMN `from_user` varchar(255) DEFAULT NULL COMMENT '发件人邮箱',
  MODIFY COLUMN `user` varchar(255) DEFAULT NULL COMMENT '发件人显示名称',
  MODIFY COLUMN `pass` varchar(255) DEFAULT NULL COMMENT 'SMTP密码或授权码（加密存储）',
  MODIFY COLUMN `port` varchar(255) DEFAULT NULL COMMENT 'SMTP端口';

SET @eladmin_email_auth_user_exists := (
  SELECT COUNT(*)
  FROM INFORMATION_SCHEMA.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'tool_email_config'
    AND COLUMN_NAME = 'auth_user'
);
SET @eladmin_email_add_auth_user_sql := IF(
  @eladmin_email_auth_user_exists = 0,
  'ALTER TABLE `tool_email_config` ADD COLUMN `auth_user` varchar(255) DEFAULT NULL COMMENT ''SMTP登录账号（留空默认使用发件人邮箱）'' AFTER `user`',
  'SELECT 1'
);
PREPARE stmt_email_auth_user FROM @eladmin_email_add_auth_user_sql;
EXECUTE stmt_email_auth_user;
DEALLOCATE PREPARE stmt_email_auth_user;

SET @eladmin_email_security_type_exists := (
  SELECT COUNT(*)
  FROM INFORMATION_SCHEMA.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'tool_email_config'
    AND COLUMN_NAME = 'security_type'
);
SET @eladmin_email_add_security_type_sql := IF(
  @eladmin_email_security_type_exists = 0,
  'ALTER TABLE `tool_email_config` ADD COLUMN `security_type` varchar(16) NOT NULL DEFAULT ''SSL'' COMMENT ''加密方式（SSL/STARTTLS/NONE）'' AFTER `auth_user`',
  'SELECT 1'
);
PREPARE stmt_email_security_type FROM @eladmin_email_add_security_type_sql;
EXECUTE stmt_email_security_type;
DEALLOCATE PREPARE stmt_email_security_type;

UPDATE `tool_email_config`
SET `security_type` = 'SSL'
WHERE `security_type` IS NULL OR TRIM(`security_type`) = '';
