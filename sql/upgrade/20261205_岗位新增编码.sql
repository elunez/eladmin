-- =====================================================================
-- 岗位表 sys_job 新增岗位编码 job_code 增量脚本（eladmin-mp / eladmin-jpa 通用）
-- 变更说明：
--   1. 在 sys_job 表 `name` 列后新增 `job_code` 字段（varchar(32) DEFAULT NULL）；
--   2. 新增唯一索引 `uniq_job_code`（`job_code`），允许多个 NULL，非空编码全局唯一；
--   3. 为默认初始化的 4 条示例岗位回填编码（仅当名称匹配且 job_code 为空、目标编码未被占用时更新）；
--   4. 执行完成后请清理 Redis 缓存（job::*、user::*）。
-- =====================================================================

-- ----------------------------
-- 1. sys_job 新增 job_code 字段与唯一索引
-- ----------------------------
ALTER TABLE `sys_job`
  ADD COLUMN `job_code` varchar(32) DEFAULT NULL COMMENT '岗位编码' AFTER `name`,
  ADD UNIQUE KEY `uniq_job_code` (`job_code`);

-- ----------------------------
-- 2. 回填默认示例岗位的岗位编码（安全防冲突）
-- ----------------------------
UPDATE `sys_job`
SET `job_code` = 'hr'
WHERE `job_id` = 8
  AND `name` = '人事专员'
  AND `job_code` IS NULL
  AND NOT EXISTS (
    SELECT 1 FROM (SELECT 1 FROM `sys_job` WHERE `job_code` = 'hr') t
  );

UPDATE `sys_job`
SET `job_code` = 'product_manager'
WHERE `job_id` = 10
  AND `name` = '产品经理'
  AND `job_code` IS NULL
  AND NOT EXISTS (
    SELECT 1 FROM (SELECT 1 FROM `sys_job` WHERE `job_code` = 'product_manager') t
  );

UPDATE `sys_job`
SET `job_code` = 'full_stack'
WHERE `job_id` = 11
  AND `name` = '全栈开发'
  AND `job_code` IS NULL
  AND NOT EXISTS (
    SELECT 1 FROM (SELECT 1 FROM `sys_job` WHERE `job_code` = 'full_stack') t
  );

UPDATE `sys_job`
SET `job_code` = 'qa'
WHERE `job_id` = 12
  AND `name` = '软件测试'
  AND `job_code` IS NULL
  AND NOT EXISTS (
    SELECT 1 FROM (SELECT 1 FROM `sys_job` WHERE `job_code` = 'qa') t
  );
