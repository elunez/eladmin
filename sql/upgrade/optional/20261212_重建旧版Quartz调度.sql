-- 仅用于从旧包名版本升级且启用了 Quartz JDBC 存储的实例。
-- 先备份数据库并停止共享本调度库的全部应用实例。以下使用默认表前缀 qrtz_ 和调度器名称 eladmin。
-- 脚本只移除可以从 sys_quartz_job 重建的旧调度记录，保留业务任务、Cron、暂停状态及执行日志。
-- 启动新版时重建已启用任务；暂停任务保持暂停，在手动恢复时重建。
-- 停机窗口内的触发不会回补。执行完成后核对已启用任务的下次触发时间。
-- 使用独立连接执行，运行前确认当前选中的是实际 Quartz 调度库。
-- 预检缺表时跳过所有清理语句，并在最后显示原因。

SELECT COUNT(*), COUNT(CASE WHEN TABLE_NAME <> 'sys_quartz_job' THEN 1 END)
INTO @eladmin_quartz_table_count, @eladmin_quartz_jdbc_table_count
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_TYPE = 'BASE TABLE'
  AND TABLE_NAME IN (
    'sys_quartz_job', 'qrtz_job_details', 'qrtz_triggers', 'qrtz_fired_triggers',
    'qrtz_cron_triggers', 'qrtz_simple_triggers', 'qrtz_simprop_triggers', 'qrtz_blob_triggers'
  );

SET @eladmin_quartz_can_migrate := (@eladmin_quartz_table_count = 8);
SET @eladmin_quartz_matched_count := 0;

SET @eladmin_quartz_sql := IF(@eladmin_quartz_can_migrate,
'DROP TEMPORARY TABLE IF EXISTS tmp_eladmin_legacy_quartz_jobs', 'DO 0');
PREPARE eladmin_quartz_step FROM @eladmin_quartz_sql;
EXECUTE eladmin_quartz_step;
DEALLOCATE PREPARE eladmin_quartz_step;

SET @eladmin_quartz_sql := IF(@eladmin_quartz_can_migrate,
'CREATE TEMPORARY TABLE tmp_eladmin_legacy_quartz_jobs LIKE qrtz_job_details', 'DO 0');
PREPARE eladmin_quartz_step FROM @eladmin_quartz_sql;
EXECUTE eladmin_quartz_step;
DEALLOCATE PREPARE eladmin_quartz_step;

START TRANSACTION;

SET @eladmin_quartz_sql := IF(@eladmin_quartz_can_migrate,
'INSERT INTO tmp_eladmin_legacy_quartz_jobs
SELECT q.*
FROM qrtz_job_details q
JOIN sys_quartz_job j ON q.job_name = CONCAT(''TASK_'', j.job_id)
WHERE q.sched_name = ''eladmin'' AND q.job_group = ''DEFAULT''
  AND q.job_class_name IN (''vip.eladmin.modules.quartz.utils.ExecutionJob'', ''me.zhengjie.modules.quartz.utils.ExecutionJob'')', 'DO 0');
PREPARE eladmin_quartz_step FROM @eladmin_quartz_sql;
EXECUTE eladmin_quartz_step;
DEALLOCATE PREPARE eladmin_quartz_step;

SET @eladmin_quartz_sql := IF(@eladmin_quartz_can_migrate,
'SELECT COUNT(*) INTO @eladmin_quartz_matched_count FROM tmp_eladmin_legacy_quartz_jobs', 'DO 0');
PREPARE eladmin_quartz_step FROM @eladmin_quartz_sql;
EXECUTE eladmin_quartz_step;
DEALLOCATE PREPARE eladmin_quartz_step;

SET @eladmin_quartz_sql := IF(@eladmin_quartz_can_migrate,
'DELETE f FROM qrtz_fired_triggers f
LEFT JOIN qrtz_triggers t
  ON t.sched_name = f.sched_name AND t.trigger_name = f.trigger_name AND t.trigger_group = f.trigger_group
JOIN tmp_eladmin_legacy_quartz_jobs q
  ON q.sched_name = f.sched_name
  AND ((q.job_name = f.job_name AND q.job_group = f.job_group)
    OR (q.job_name = t.job_name AND q.job_group = t.job_group))', 'DO 0');
PREPARE eladmin_quartz_step FROM @eladmin_quartz_sql;
EXECUTE eladmin_quartz_step;
DEALLOCATE PREPARE eladmin_quartz_step;

SET @eladmin_quartz_sql := IF(@eladmin_quartz_can_migrate,
'DELETE c FROM qrtz_cron_triggers c
JOIN qrtz_triggers t
  ON t.sched_name = c.sched_name AND t.trigger_name = c.trigger_name AND t.trigger_group = c.trigger_group
JOIN tmp_eladmin_legacy_quartz_jobs q
  ON q.sched_name = t.sched_name AND q.job_name = t.job_name AND q.job_group = t.job_group', 'DO 0');
PREPARE eladmin_quartz_step FROM @eladmin_quartz_sql;
EXECUTE eladmin_quartz_step;
DEALLOCATE PREPARE eladmin_quartz_step;

SET @eladmin_quartz_sql := IF(@eladmin_quartz_can_migrate,
'DELETE c FROM qrtz_simple_triggers c
JOIN qrtz_triggers t
  ON t.sched_name = c.sched_name AND t.trigger_name = c.trigger_name AND t.trigger_group = c.trigger_group
JOIN tmp_eladmin_legacy_quartz_jobs q
  ON q.sched_name = t.sched_name AND q.job_name = t.job_name AND q.job_group = t.job_group', 'DO 0');
PREPARE eladmin_quartz_step FROM @eladmin_quartz_sql;
EXECUTE eladmin_quartz_step;
DEALLOCATE PREPARE eladmin_quartz_step;

SET @eladmin_quartz_sql := IF(@eladmin_quartz_can_migrate,
'DELETE c FROM qrtz_simprop_triggers c
JOIN qrtz_triggers t
  ON t.sched_name = c.sched_name AND t.trigger_name = c.trigger_name AND t.trigger_group = c.trigger_group
JOIN tmp_eladmin_legacy_quartz_jobs q
  ON q.sched_name = t.sched_name AND q.job_name = t.job_name AND q.job_group = t.job_group', 'DO 0');
PREPARE eladmin_quartz_step FROM @eladmin_quartz_sql;
EXECUTE eladmin_quartz_step;
DEALLOCATE PREPARE eladmin_quartz_step;

SET @eladmin_quartz_sql := IF(@eladmin_quartz_can_migrate,
'DELETE c FROM qrtz_blob_triggers c
JOIN qrtz_triggers t
  ON t.sched_name = c.sched_name AND t.trigger_name = c.trigger_name AND t.trigger_group = c.trigger_group
JOIN tmp_eladmin_legacy_quartz_jobs q
  ON q.sched_name = t.sched_name AND q.job_name = t.job_name AND q.job_group = t.job_group', 'DO 0');
PREPARE eladmin_quartz_step FROM @eladmin_quartz_sql;
EXECUTE eladmin_quartz_step;
DEALLOCATE PREPARE eladmin_quartz_step;

SET @eladmin_quartz_sql := IF(@eladmin_quartz_can_migrate,
'DELETE t FROM qrtz_triggers t
JOIN tmp_eladmin_legacy_quartz_jobs q
  ON q.sched_name = t.sched_name AND q.job_name = t.job_name AND q.job_group = t.job_group', 'DO 0');
PREPARE eladmin_quartz_step FROM @eladmin_quartz_sql;
EXECUTE eladmin_quartz_step;
DEALLOCATE PREPARE eladmin_quartz_step;

SET @eladmin_quartz_sql := IF(@eladmin_quartz_can_migrate,
'DELETE j FROM qrtz_job_details j
JOIN tmp_eladmin_legacy_quartz_jobs q
  ON q.sched_name = j.sched_name AND q.job_name = j.job_name AND q.job_group = j.job_group', 'DO 0');
PREPARE eladmin_quartz_step FROM @eladmin_quartz_sql;
EXECUTE eladmin_quartz_step;
DEALLOCATE PREPARE eladmin_quartz_step;

COMMIT;

SET @eladmin_quartz_sql := IF(@eladmin_quartz_can_migrate,
'DROP TEMPORARY TABLE tmp_eladmin_legacy_quartz_jobs', 'DO 0');
PREPARE eladmin_quartz_step FROM @eladmin_quartz_sql;
EXECUTE eladmin_quartz_step;
DEALLOCATE PREPARE eladmin_quartz_step;

SELECT CASE
  WHEN DATABASE() IS NULL THEN '已跳过：请先选择数据库'
  WHEN @eladmin_quartz_jdbc_table_count = 0 THEN '已跳过：当前库没有默认 Quartz JDBC 调度表。内存模式无需执行；JDBC 模式请核对数据库和表前缀'
  WHEN NOT @eladmin_quartz_can_migrate THEN '已跳过：Quartz 升级所需表不齐全，请核对数据库、表前缀和表结构'
  WHEN @eladmin_quartz_matched_count = 0 THEN '清理完成（未匹配到旧包名调度记录，共清理 0 条）：若为旧版 JDBC 调度库请核对调度器名称、表前缀和 job_class_name'
  ELSE CONCAT('清理完成（共清理 ', @eladmin_quartz_matched_count, ' 条旧调度任务）：请启动新版并核对已启用任务的下次触发时间')
END AS quartz_upgrade_status;
