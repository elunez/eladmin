-- =====================================================================
-- 数据字典表 sys_dict / sys_dict_detail 结构优化增量脚本（eladmin-mp / eladmin-jpa 通用）
-- 变更说明：
--   1. sys_dict 切换为 ROW_FORMAT=DYNAMIC 并新增字典编码唯一索引 `uk_sys_dict_name` (`name`)；
--   2. sys_dict_detail 切换为 ROW_FORMAT=DYNAMIC，将 `dict_id` 对齐为 bigint(20) NOT NULL；
--   3. sys_dict_detail 新增 `tag_type`（标签样式，varchar(32)）与 `enabled`（启用状态，bit(1)，默认启用）；
--   4. sys_dict_detail 新增联合唯一索引 `uk_dict_id_value` (`dict_id`, `value`)；
--   5. 为内置状态类字典（user_status / dept_status / job_status）安全回填默认标签样式；
--   6. 执行前请先确认库中不存在重复的 sys_dict.name、重复的 (dict_id, value) 或 dict_id 为 NULL 的脏数据；
--      执行完成后请清理 Redis 字典缓存（dict::*）。
-- =====================================================================

-- ----------------------------
-- 1. sys_dict 切 DYNAMIC 行格式并增加编码唯一索引
-- ----------------------------
ALTER TABLE `sys_dict`
  ROW_FORMAT=DYNAMIC,
  ADD UNIQUE KEY `uk_sys_dict_name` (`name`) USING BTREE;

-- ----------------------------
-- 2. sys_dict_detail 对齐 dict_id、新增 tag_type / enabled 字段与联合唯一索引
-- ----------------------------
ALTER TABLE `sys_dict_detail`
  ROW_FORMAT=DYNAMIC,
  MODIFY COLUMN `dict_id` bigint(20) NOT NULL COMMENT '字典id',
  ADD COLUMN `tag_type` varchar(32) DEFAULT NULL COMMENT '标签样式' AFTER `value`,
  ADD COLUMN `enabled` bit(1) NOT NULL DEFAULT b'1' COMMENT '状态：1启用、0停用' AFTER `dict_sort`,
  ADD UNIQUE KEY `uk_dict_id_value` (`dict_id`, `value`) USING BTREE;

-- ----------------------------
-- 3. 为内置状态字典安全回填默认标签样式（仅当 tag_type 为空时更新）
-- ----------------------------
UPDATE `sys_dict_detail` dd
  INNER JOIN `sys_dict` d ON dd.`dict_id` = d.`dict_id`
SET dd.`tag_type` = 'success'
WHERE d.`name` IN ('user_status', 'dept_status', 'job_status')
  AND dd.`value` = 'true'
  AND dd.`tag_type` IS NULL;

UPDATE `sys_dict_detail` dd
  INNER JOIN `sys_dict` d ON dd.`dict_id` = d.`dict_id`
SET dd.`tag_type` = 'danger'
WHERE d.`name` IN ('user_status', 'dept_status', 'job_status')
  AND dd.`value` = 'false'
  AND dd.`tag_type` IS NULL;
