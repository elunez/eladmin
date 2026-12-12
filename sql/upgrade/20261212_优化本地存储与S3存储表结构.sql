-- 优化本地存储与 S3 存储表结构（历史数据平滑迁移）
-- 1. tool_local_storage：移除 real_name，新增 mime_type，size 转为字节数，path 改为相对路径并补充创建时间索引
ALTER TABLE `tool_local_storage`
    ADD COLUMN `mime_type` varchar(128) NOT NULL DEFAULT '' COMMENT '文件MIME类型' AFTER `type`,
    ADD COLUMN `size_bytes` bigint(20) NOT NULL DEFAULT 0 COMMENT '文件大小（字节）' AFTER `mime_type`;

UPDATE `tool_local_storage`
SET `size_bytes` = CASE
        WHEN `size` IS NULL OR TRIM(`size`) = '' THEN 0
        WHEN UPPER(TRIM(`size`)) LIKE '%GB' THEN ROUND(CAST(REPLACE(UPPER(TRIM(`size`)), 'GB', '') AS DECIMAL(20, 4)) * 1073741824)
        WHEN UPPER(TRIM(`size`)) LIKE '%MB' THEN ROUND(CAST(REPLACE(UPPER(TRIM(`size`)), 'MB', '') AS DECIMAL(20, 4)) * 1048576)
        WHEN UPPER(TRIM(`size`)) LIKE '%KB' THEN ROUND(CAST(REPLACE(UPPER(TRIM(`size`)), 'KB', '') AS DECIMAL(20, 4)) * 1024)
        WHEN UPPER(TRIM(`size`)) LIKE '%B' THEN ROUND(CAST(REPLACE(UPPER(TRIM(`size`)), 'B', '') AS DECIMAL(20, 4)))
        WHEN TRIM(`size`) REGEXP '^[0-9]+(\\.[0-9]+)?$' THEN ROUND(CAST(TRIM(`size`) AS DECIMAL(20, 4)))
        ELSE 0
    END,
    `suffix` = LEFT(LOWER(COALESCE(TRIM(`suffix`), '')), 32),
    `type` = LEFT(COALESCE(NULLIF(TRIM(`type`), ''), '其他'), 32),
    `path` = LEFT(
        CASE
            WHEN `real_name` IS NOT NULL AND TRIM(`real_name`) <> ''
                THEN CONCAT(COALESCE(NULLIF(TRIM(`type`), ''), '其他'), '/', TRIM(`real_name`))
            ELSE COALESCE(TRIM(`path`), '')
        END,
        512
    );

UPDATE `tool_local_storage`
SET `name` = CASE
        WHEN `suffix` <> '' AND RIGHT(LOWER(COALESCE(NULLIF(TRIM(`name`), ''), NULLIF(TRIM(`real_name`), ''), CONCAT('file_', `storage_id`))), CHAR_LENGTH(`suffix`) + 1) <> CONCAT('.', `suffix`)
            THEN CONCAT(
                LEFT(COALESCE(NULLIF(TRIM(`name`), ''), NULLIF(TRIM(`real_name`), ''), CONCAT('file_', `storage_id`)), 254 - CHAR_LENGTH(`suffix`)),
                '.',
                `suffix`
            )
        ELSE LEFT(COALESCE(NULLIF(TRIM(`name`), ''), NULLIF(TRIM(`real_name`), ''), CONCAT('file_', `storage_id`)), 255)
    END;

ALTER TABLE `tool_local_storage`
    DROP COLUMN `real_name`,
    DROP COLUMN `size`,
    MODIFY COLUMN `name` varchar(255) NOT NULL COMMENT '文件名称',
    MODIFY COLUMN `suffix` varchar(32) NOT NULL DEFAULT '' COMMENT '文件后缀',
    MODIFY COLUMN `type` varchar(32) NOT NULL DEFAULT '其他' COMMENT '文件分类',
    CHANGE COLUMN `size_bytes` `size` bigint(20) NOT NULL DEFAULT 0 COMMENT '文件大小（字节）',
    MODIFY COLUMN `path` varchar(512) NOT NULL COMMENT '相对存储路径' AFTER `size`,
    ADD KEY `idx_local_storage_create_time` (`create_time`) USING BTREE;

-- 2. tool_s3_storage：去掉 file_ 前缀，移除冗余 file_real_name，新增 bucket 与分类 type，size 转为字节数，file_path 改为 object_key
ALTER TABLE `tool_s3_storage`
    ADD COLUMN `bucket` varchar(100) NOT NULL DEFAULT '' COMMENT '存储桶' AFTER `file_name`,
    ADD COLUMN `type` varchar(32) NOT NULL DEFAULT '其他' COMMENT '文件分类' AFTER `file_type`,
    ADD COLUMN `size_bytes` bigint(20) NOT NULL DEFAULT 0 COMMENT '文件大小（字节）' AFTER `file_mime_type`;

UPDATE `tool_s3_storage`
SET `size_bytes` = CASE
        WHEN `file_size` IS NULL OR TRIM(`file_size`) = '' THEN 0
        WHEN UPPER(TRIM(`file_size`)) LIKE '%GB' THEN ROUND(CAST(REPLACE(UPPER(TRIM(`file_size`)), 'GB', '') AS DECIMAL(20, 4)) * 1073741824)
        WHEN UPPER(TRIM(`file_size`)) LIKE '%MB' THEN ROUND(CAST(REPLACE(UPPER(TRIM(`file_size`)), 'MB', '') AS DECIMAL(20, 4)) * 1048576)
        WHEN UPPER(TRIM(`file_size`)) LIKE '%KB' THEN ROUND(CAST(REPLACE(UPPER(TRIM(`file_size`)), 'KB', '') AS DECIMAL(20, 4)) * 1024)
        WHEN UPPER(TRIM(`file_size`)) LIKE '%B' THEN ROUND(CAST(REPLACE(UPPER(TRIM(`file_size`)), 'B', '') AS DECIMAL(20, 4)))
        WHEN TRIM(`file_size`) REGEXP '^[0-9]+(\\.[0-9]+)?$' THEN ROUND(CAST(TRIM(`file_size`) AS DECIMAL(20, 4)))
        ELSE 0
    END,
    `file_type` = LEFT(LOWER(COALESCE(TRIM(`file_type`), '')), 32),
    `type` = CASE
        WHEN LOWER(TRIM(`file_type`)) IN ('bmp','dib','pcp','dif','wmf','gif','jpg','tif','eps','psd','cdr','iff','tga','pcd','mpt','png','jpeg') THEN '图片'
        WHEN LOWER(TRIM(`file_type`)) IN ('txt','doc','pdf','ppt','pps','xlsx','xls','docx') THEN '文档'
        WHEN LOWER(TRIM(`file_type`)) IN ('mp3','wav','wma','mpa','ram','ra','aac','aif','m4a') THEN '音乐'
        WHEN LOWER(TRIM(`file_type`)) IN ('avi','mpg','mpe','mpeg','asf','wmv','mov','qt','rm','mp4','flv','m4v','webm','ogv','ogg') THEN '视频'
        ELSE '其他'
    END,
    `file_mime_type` = LEFT(COALESCE(TRIM(`file_mime_type`), ''), 128),
    `file_name` = LEFT(COALESCE(NULLIF(TRIM(`file_name`), ''), CONCAT('file_', `storage_id`)), 255);

ALTER TABLE `tool_s3_storage`
    DROP COLUMN `file_real_name`,
    DROP COLUMN `file_size`,
    CHANGE COLUMN `file_name` `name` varchar(255) NOT NULL COMMENT '文件名称',
    CHANGE COLUMN `file_type` `suffix` varchar(32) NOT NULL DEFAULT '' COMMENT '文件后缀' AFTER `bucket`,
    MODIFY COLUMN `type` varchar(32) NOT NULL DEFAULT '其他' COMMENT '文件分类' AFTER `suffix`,
    CHANGE COLUMN `file_mime_type` `mime_type` varchar(128) NOT NULL DEFAULT '' COMMENT '文件MIME类型' AFTER `type`,
    CHANGE COLUMN `size_bytes` `size` bigint(20) NOT NULL DEFAULT 0 COMMENT '文件大小（字节）' AFTER `mime_type`,
    CHANGE COLUMN `file_path` `object_key` varchar(512) NOT NULL COMMENT '对象存储键' AFTER `size`,
    MODIFY COLUMN `create_by` varchar(255) DEFAULT NULL COMMENT '创建者',
    MODIFY COLUMN `update_by` varchar(255) DEFAULT NULL COMMENT '更新者',
    MODIFY COLUMN `create_time` datetime DEFAULT NULL COMMENT '创建日期',
    MODIFY COLUMN `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    ADD KEY `idx_s3_storage_create_time` (`create_time`) USING BTREE;
